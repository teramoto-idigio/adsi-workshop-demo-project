"use client";

import Link from "next/link";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import type { LeaveStatus, LeaveType } from "./leave-api";
import { useLeaveBalance, useLeaves } from "./useLeaves";

const STATUS_LABELS: Record<LeaveStatus, string> = {
  PENDING: "申請中",
  APPROVED: "承認済",
  REJECTED: "却下",
};

const TYPE_LABELS: Record<LeaveType, string> = {
  FULL_DAY: "全日",
  AM_HALF: "AM休",
  PM_HALF: "PM休",
};

const STATUS_COLORS: Record<LeaveStatus, string> = {
  PENDING: "text-yellow-600",
  APPROVED: "text-green-600",
  REJECTED: "text-red-600",
};

function formatDateRange(startDate: string, endDate: string): string {
  const start = startDate.slice(5).replace("-", "/");
  const end = endDate.slice(5).replace("-", "/");
  return start === end ? start : `${start}-${end}`;
}

export function LeaveRequestList() {
  const [statusFilter, setStatusFilter] = useState<LeaveStatus | undefined>();
  const { data: leaves, isLoading } = useLeaves(statusFilter);
  const { data: balance } = useLeaveBalance();

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <select
            value={statusFilter ?? ""}
            onChange={(e) =>
              setStatusFilter((e.target.value || undefined) as LeaveStatus | undefined)
            }
            className="rounded-md border px-3 py-1.5 text-sm"
          >
            <option value="">全て</option>
            <option value="PENDING">申請中</option>
            <option value="APPROVED">承認済</option>
            <option value="REJECTED">却下</option>
          </select>
          {balance && (
            <span className="text-sm text-muted-foreground">
              残日数:{" "}
              <span className="font-medium text-foreground">{balance.annualLeaveBalance}</span> 日
            </span>
          )}
        </div>
        <Link href="/leaves/new">
          <Button size="sm">新規申請</Button>
        </Link>
      </div>

      {isLoading ? (
        <p className="text-muted-foreground">読み込み中...</p>
      ) : !leaves?.length ? (
        <p className="text-muted-foreground">申請はありません</p>
      ) : (
        <div className="overflow-x-auto rounded-lg border">
          <table className="w-full text-sm">
            <thead className="border-b bg-muted/50">
              <tr>
                <th className="px-4 py-2 text-left font-medium">期間</th>
                <th className="px-4 py-2 text-left font-medium">種類</th>
                <th className="px-4 py-2 text-right font-medium">日数</th>
                <th className="px-4 py-2 text-left font-medium">状態</th>
                <th className="px-4 py-2 text-left font-medium">承認者</th>
                <th className="px-4 py-2 text-left font-medium">申請日</th>
              </tr>
            </thead>
            <tbody>
              {leaves.map((leave) => (
                <tr key={leave.id} className="border-b last:border-0">
                  <td className="px-4 py-2">{formatDateRange(leave.startDate, leave.endDate)}</td>
                  <td className="px-4 py-2">{TYPE_LABELS[leave.leaveType]}</td>
                  <td className="px-4 py-2 text-right">{leave.daysUsed}</td>
                  <td className={`px-4 py-2 ${STATUS_COLORS[leave.status]}`}>
                    {STATUS_LABELS[leave.status]}
                  </td>
                  <td className="px-4 py-2">{leave.approverName ?? "—"}</td>
                  <td className="px-4 py-2 text-muted-foreground">
                    {leave.createdAt.slice(0, 10)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
