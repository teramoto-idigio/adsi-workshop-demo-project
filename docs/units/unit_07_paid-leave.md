# Unit 07: 有給休暇申請

設計: `docs/design/06-paid-leave-design.md`

## スコープ

- 有給休暇申請の CRUD（申請・一覧・承認・却下）
- 残日数管理（Employee.annualLeaveBalance）
- 承認時の AttendanceRecord 自動生成
- フロントエンド（申請フォーム・一覧・承認画面）

## 実装フェーズ

### Phase 1: Backend — DB & Entity

| # | 内容 | ファイル |
|---|------|---------|
| 1 | Flyway: employees に annual_leave_balance 追加 | `V6__add_annual_leave_balance_to_employees.sql` |
| 2 | Flyway: leave_requests テーブル作成 | `V7__create_leave_requests.sql` |
| 3 | LeaveType enum | `leave/entity/LeaveType.java` |
| 4 | LeaveStatus enum | `leave/entity/LeaveStatus.java` |
| 5 | LeaveRequest entity | `leave/entity/LeaveRequest.java` |
| 6 | Employee entity に annualLeaveBalance 追加 | `employee/entity/Employee.java` |

### Phase 2: Backend — Repository & Service

| # | 内容 | ファイル |
|---|------|---------|
| 1 | LeaveRequestRepository | `leave/repository/LeaveRequestRepository.java` |
| 2 | LeaveService interface | `leave/service/LeaveService.java` |
| 3 | LeaveServiceImpl（申請・一覧・承認・却下） | `leave/service/LeaveServiceImpl.java` |
| 4 | DTO records | `leave/dto/*.java` |

テストケース:
- 全日申請: 残日数から消費日数が引かれること
- 半休申請: 0.5日消費されること
- 残日数不足で申請不可
- 半休で期間指定するとエラー
- 承認時に AttendanceRecord が生成されること
- 承認時に残日数が減算されること
- 却下時に残日数は変わらないこと
- 部門マネージャーのみ承認可能

### Phase 3: Backend — Controller

| # | 内容 | ファイル |
|---|------|---------|
| 1 | LeaveController | `leave/controller/LeaveController.java` |

テストケース:
- POST /api/leaves → 201
- GET /api/leaves?requesterId=... → 200
- GET /api/leaves/pending?managerId=... → 200
- PATCH /api/leaves/{id}/approve → 200
- PATCH /api/leaves/{id}/reject → 200
- バリデーションエラー → 400

### Phase 4: Frontend

| # | 内容 | ファイル |
|---|------|---------|
| 1 | API クライアント | `features/leave/leave-api.ts` |
| 2 | React Query hooks | `features/leave/useLeaves.ts` |
| 3 | 申請フォーム | `features/leave/LeaveRequestForm.tsx` |
| 4 | 申請一覧 | `features/leave/LeaveRequestList.tsx` |
| 5 | 承認待ち一覧 | `features/leave/PendingLeaveList.tsx` |
| 6 | ルーティング追加 | `app/leaves/`, `app/approvals/leaves/` |

## 依存関係

- Phase 1 → Phase 2 → Phase 3 → Phase 4（直列）
- 既存の `employee` / `attendance` ドメインに軽微な変更あり

## 見積もり

Backend: Phase 1〜3 で 1セッション  
Frontend: Phase 4 で 1セッション
