# 有給休暇申請機能 — 設計

要求仕様: `docs/working/requirements/03-paid-leave-qa.md`

---

## 1. ドメイン分析

### 新規 Entity

#### LeaveRequest（有給休暇申請）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| requester | Employee | FK, NOT NULL | 申請者 |
| approver | Employee | FK, nullable | 承認/却下した上長。処理前は null |
| startDate | LocalDate | NOT NULL | 開始日 |
| endDate | LocalDate | NOT NULL | 終了日（単日の場合は startDate と同じ） |
| leaveType | LeaveType (enum) | NOT NULL | FULL_DAY / AM_HALF / PM_HALF |
| status | LeaveStatus (enum) | NOT NULL | PENDING / APPROVED / REJECTED |
| rejectReason | String(500) | nullable | 却下理由 |
| daysUsed | BigDecimal | NOT NULL | 消費日数（全日=1.0×日数, 半休=0.5） |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- `leaveType` が AM_HALF / PM_HALF の場合、`startDate == endDate` でなければならない（半休は単日のみ）
- `endDate >= startDate`
- `daysUsed` は申請時に自動計算: 全日 = (endDate - startDate + 1), 半休 = 0.5
- 申請時に残日数チェック: `employee.annualLeaveBalance >= daysUsed` でなければ申請不可
- 承認時に `AttendanceRecord` を自動生成（`workType = "PAID_LEAVE"` / `"AM_LEAVE"` / `"PM_LEAVE"`）
- 承認者は申請者の所属部署の上長（勤怠修正と同じルール）

### Employee 拡張

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| annualLeaveBalance | BigDecimal | NOT NULL, DEFAULT 20.0 | 有給残日数（MAX 20） |

### 新規 Enum

#### LeaveType（有給種別）

```
FULL_DAY  — 全日休
AM_HALF   — 午前半休
PM_HALF   — 午後半休
```

#### LeaveStatus（有給申請ステータス）

```
PENDING   — 申請中（上長の承認待ち）
APPROVED  — 承認済み（勤怠データに反映済み）
REJECTED  — 却下
```

---

## 2. DB 設計

### employees テーブルへのカラム追加

```sql
-- V6__add_annual_leave_balance_to_employees.sql
ALTER TABLE employees ADD COLUMN annual_leave_balance DECIMAL(4,1) NOT NULL DEFAULT 20.0;
```

### leave_requests テーブル（新規）

| カラム | 型 | 制約 | 説明 |
|--------|-----|------|------|
| id | uuid | PK | UUID v7 |
| requester_id | uuid | FK → employees(id), NOT NULL | 申請者 |
| approver_id | uuid | FK → employees(id) | 承認/却下した上長（処理前は null） |
| start_date | date | NOT NULL | 開始日 |
| end_date | date | NOT NULL | 終了日 |
| leave_type | varchar(20) | NOT NULL, CHECK | FULL_DAY / AM_HALF / PM_HALF |
| status | varchar(20) | NOT NULL, CHECK | PENDING / APPROVED / REJECTED |
| reject_reason | varchar(500) | | 却下理由 |
| days_used | decimal(4,1) | NOT NULL | 消費日数 |
| version | bigint | NOT NULL, DEFAULT 0 | 楽観ロック |
| created_at | timestamp with time zone | NOT NULL | 作成日時 |
| updated_at | timestamp with time zone | NOT NULL | 更新日時 |

```sql
-- V7__create_leave_requests.sql
CREATE TABLE leave_requests (
    id UUID PRIMARY KEY,
    requester_id UUID NOT NULL REFERENCES employees(id),
    approver_id UUID REFERENCES employees(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    leave_type VARCHAR(20) NOT NULL CHECK (leave_type IN ('FULL_DAY', 'AM_HALF', 'PM_HALF')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reject_reason VARCHAR(500),
    days_used DECIMAL(4,1) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_leave_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_half_day_single CHECK (
        leave_type = 'FULL_DAY' OR start_date = end_date
    )
);

CREATE INDEX idx_leave_requests_requester ON leave_requests(requester_id);
CREATE INDEX idx_leave_requests_status ON leave_requests(status);
CREATE INDEX idx_leave_requests_dates ON leave_requests(start_date, end_date);
```

### ER 図（有給関連の追加部分）

```
┌─────────────────────────┐
│       employees         │
├─────────────────────────┤
│ ...                     │
│ annual_leave_balance    │  ← 追加
└──────┬──────────────────┘
       │1
       │
       │  N
┌──────▼──────────────────┐
│    leave_requests       │
├─────────────────────────┤
│ id (PK)                 │
│ requester_id (FK)       │
│ approver_id (FK)        │         ┌─────────────────────────────┐
│ start_date              │         │    attendance_records       │
│ end_date                │         ├─────────────────────────────┤
│ leave_type              │ 承認時→  │ work_type = 'PAID_LEAVE'   │
│ status                  │ 自動生成 │         / 'AM_LEAVE'       │
│ days_used               │         │         / 'PM_LEAVE'       │
│ reject_reason           │         └─────────────────────────────┘
│ version                 │
│ created_at              │
│ updated_at              │
└─────────────────────────┘
```

---

## 3. API 設計

### エンドポイント一覧

| メソッド | パス | 説明 | 認可 |
|---------|------|------|------|
| POST | `/api/leaves` | 有給休暇申請を作成 | 全ロール |
| GET | `/api/leaves?requesterId={id}&status={opt}` | 自分の申請一覧 | 全ロール |
| GET | `/api/leaves/pending?managerId={id}` | 承認待ち一覧（部下の申請） | マネージャー |
| PATCH | `/api/leaves/{id}/approve?approverId={id}&version={v}` | 承認 | マネージャー |
| PATCH | `/api/leaves/{id}/reject?approverId={id}` | 却下 | マネージャー |
| GET | `/api/leaves/balance?employeeId={id}` | 残日数照会 | 全ロール |

### POST /api/leaves — 有給休暇申請

Request:
```json
{
  "requesterId": "019059a1-...",
  "startDate": "2026-07-15",
  "endDate": "2026-07-18",
  "leaveType": "FULL_DAY"
}
```

Response (201):
```json
{
  "id": "019059a1-...",
  "requesterId": "019059a1-...",
  "requesterName": "田中太郎",
  "startDate": "2026-07-15",
  "endDate": "2026-07-18",
  "leaveType": "FULL_DAY",
  "daysUsed": 4.0,
  "status": "PENDING",
  "createdAt": "2026-07-13T10:00:00Z"
}
```

Error (400):
- 残日数不足: `"有給残日数が不足しています（残: 2.0日、申請: 4.0日）"`
- 半休で期間指定: `"半休は単日のみ申請できます"`
- 開始日 > 終了日: `"終了日は開始日以降を指定してください"`

### GET /api/leaves?requesterId={id}&status={opt} — 自分の申請一覧

Response (200):
```json
[
  {
    "id": "019059a1-...",
    "startDate": "2026-07-15",
    "endDate": "2026-07-18",
    "leaveType": "FULL_DAY",
    "daysUsed": 4.0,
    "status": "APPROVED",
    "approverName": "山田花子",
    "createdAt": "2026-07-13T10:00:00Z"
  }
]
```

### GET /api/leaves/pending?managerId={id} — 承認待ち一覧

Response (200):
```json
[
  {
    "id": "019059a1-...",
    "requesterId": "019059a1-...",
    "requesterName": "田中太郎",
    "startDate": "2026-07-15",
    "endDate": "2026-07-18",
    "leaveType": "FULL_DAY",
    "daysUsed": 4.0,
    "status": "PENDING",
    "version": 0,
    "createdAt": "2026-07-13T10:00:00Z"
  }
]
```

### PATCH /api/leaves/{id}/approve?approverId={id}&version={v} — 承認

処理:
1. 申請者の `annualLeaveBalance` から `daysUsed` を減算
2. 対象期間の各日に `AttendanceRecord` を生成（`workType` = `PAID_LEAVE` / `AM_LEAVE` / `PM_LEAVE`）
3. ステータスを APPROVED に更新

Response (200):
```json
{
  "id": "019059a1-...",
  "status": "APPROVED",
  "approverName": "山田花子",
  "daysUsed": 4.0
}
```

### PATCH /api/leaves/{id}/reject?approverId={id} — 却下

Request:
```json
{
  "reason": "繁忙期のため日程をずらしてください",
  "version": 0
}
```

Response (200):
```json
{
  "id": "019059a1-...",
  "status": "REJECTED",
  "rejectReason": "繁忙期のため日程をずらしてください"
}
```

### GET /api/leaves/balance?employeeId={id} — 残日数照会

Response (200):
```json
{
  "employeeId": "019059a1-...",
  "annualLeaveBalance": 16.0
}
```

---

## 4. 画面設計

### 新規画面

| 画面 | パス | コンポーネント | 説明 |
|------|------|-------------|------|
| 有給申請フォーム | `/leaves/new` | `LeaveRequestForm` | 期間・種類を選んで申請 |
| 有給申請一覧 | `/leaves` | `LeaveRequestList` | 自分の申請履歴（ステータスフィルタ付き） |
| 有給承認一覧 | `/approvals/leaves` | `PendingLeaveList` | マネージャー向け承認待ち一覧 |

### LeaveRequestForm

```
┌─────────────────────────────────────┐
│ 有給休暇申請                         │
├─────────────────────────────────────┤
│                                     │
│  種類:  ○ 全日  ○ AM休  ○ PM休     │
│                                     │
│  開始日: [2026-07-15]               │
│  終了日: [2026-07-18]  ← 全日のみ表示│
│                                     │
│  消費日数: 4.0 日                    │
│  残日数:  16.0 日 → 12.0 日         │
│                                     │
│  [申請する]                          │
└─────────────────────────────────────┘
```

- 半休選択時は終了日を非表示（単日のみ）
- 消費日数・残日数をリアルタイム表示

### LeaveRequestList

```
┌──────────────────────────────────────────────────┐
│ 有給休暇申請一覧        残日数: 16.0日           │
├──────────────────────────────────────────────────┤
│ ステータス: [全て ▼]                              │
├──────┬──────────┬──────┬──────┬────────┬─────────┤
│ 期間 │ 種類     │ 日数 │ 状態 │ 承認者 │ 申請日  │
├──────┼──────────┼──────┼──────┼────────┼─────────┤
│7/15-18│ 全日    │ 4.0  │承認済│山田花子│ 7/13   │
│7/22  │ AM休     │ 0.5  │申請中│ —     │ 7/13   │
└──────┴──────────┴──────┴──────┴────────┴─────────┘
```

### PendingLeaveList（マネージャー向け）

```
┌────────────────────────────────────────────────────────┐
│ 有給休暇 承認待ち一覧                                   │
├──────────┬──────────┬──────┬──────┬─────────┬──────────┤
│ 申請者   │ 期間     │ 種類 │ 日数 │ 申請日  │ 操作     │
├──────────┼──────────┼──────┼──────┼─────────┼──────────┤
│ 田中太郎 │ 7/15-18  │ 全日 │ 4.0  │ 7/13   │[承認][却下]│
└──────────┴──────────┴──────┴──────┴─────────┴──────────┘
```

---

## 5. パッケージ構成（追加分）

```
com.example.attendance
└── leave/              — 有給休暇申請
    ├── controller/
    │   └── LeaveController.java
    ├── service/
    │   ├── LeaveService.java (interface)
    │   └── LeaveServiceImpl.java
    ├── repository/
    │   └── LeaveRequestRepository.java
    ├── entity/
    │   ├── LeaveRequest.java
    │   ├── LeaveType.java (enum)
    │   └── LeaveStatus.java (enum)
    └── dto/
        ├── LeaveCreateRequest.java (record)
        ├── LeaveResponse.java (record)
        ├── PendingLeaveResponse.java (record)
        ├── LeaveRejectRequest.java (record)
        └── LeaveBalanceResponse.java (record)
```

フロントエンド:
```
packages/frontend/src/features/leave/
├── leave-api.ts
├── useLeaves.ts
├── LeaveRequestForm.tsx
├── LeaveRequestList.tsx
└── PendingLeaveList.tsx
```

---

## 6. ドメイン間の依存

```
leave → employee（申請者・承認者の参照、残日数の更新）
leave → attendance（承認時に AttendanceRecord を自動生成）
```

---

## 7. 承認時の処理フロー

```
1. LeaveRequest の status を APPROVED に更新
2. approver をセット
3. Employee の annualLeaveBalance を daysUsed 分減算
4. 対象期間の各日に AttendanceRecord を生成:
   - workDate = 各日
   - clockIn = null（有給のため打刻なし）→ 要検討※
   - clockOut = null
   - workType = "PAID_LEAVE" / "AM_LEAVE" / "PM_LEAVE"
   - corrected = false
5. すべて @Transactional で一括
```

※ 既存 AttendanceRecord の clockIn は NOT NULL 制約あり。有給レコードの場合は規定時間（09:00/18:00 JST）を入れるか、制約を見直す必要あり。

### 設計判断: 有給の AttendanceRecord

| 案 | メリット | デメリット |
|----|---------|-----------|
| A: clockIn/clockOut にダミー値（09:00-18:00） | 既存制約を変えない | 実態と乖離する |
| B: clockIn を nullable に変更 | 正確 | 既存コードへの影響大 |
| C: 有給は AttendanceRecord を生成しない | シンプル | 月次集計で有給を別途マージ必要 |

**推奨: 案A** — clockIn=09:00, clockOut=18:00 (JST) のダミー値を入れ、`workType` で有給と判別する。既存の NOT NULL 制約・集計ロジックへの影響が最小。

---

## 8. 設計判断まとめ

| 項目 | 決定 | 根拠 |
|------|------|------|
| エンティティ | LeaveRequest（独立） | 勤怠修正と類似だが目的が違う |
| 残日数管理 | Employee.annualLeaveBalance | シンプル。年度切替は今回スコープ外 |
| 消費日数の型 | BigDecimal(4,1) | 半休 0.5 を正確に表現 |
| 承認後の反映 | AttendanceRecord を自動生成 | 月次集計に統合できる |
| 有給レコードの clockIn/Out | ダミー値（09:00-18:00 JST） | 既存 NOT NULL 制約を維持 |
| 半休の期間制約 | DB CHECK 制約で担保 | アプリ層 + DB 層の二重チェック |
| 申請理由 | なし | 要件通り |
