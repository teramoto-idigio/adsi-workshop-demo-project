"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import type { LeaveType } from "./leave-api";
import { useApproveLeave, usePendingLeaves, useRejectLeave } from "./useLeaves";

const TYPE_LABELS: Record<LeaveType, string> = {
  FULL_DAY: "全日",
  AM_HALF: "AM休",
  PM_HALF: "PM休",
};

function formatDateRange(startDate: string, endDate: string): string {
  const start = startDate.slice(5).replace("-", "/");
  const end = endDate.slice(5).replace("-", "/");
  return start === end ? start : `${start}-${end}`;
}

export function PendingLeaveList() {
  const { data: pendingLeaves, isLoading } = usePendingLeaves();
  const approveMutation = useApproveLeave();
  const rejectMutation = useRejectLeave();

  const [rejectingId, setRejectingId] = useState<string | null>(null);
  const [rejectReason, setRejectReason] = useState("");

  function handleApprove(id: string, version: number) {
    approveMutation.mutate({ id, version });
  }

  function handleReject(id: string, version: number) {
    if (!rejectReason.trim()) return;
    rejectMutation.mutate(
      { id, reason: rejectReason.trim(), version },
      {
        onSuccess: () => {
          setRejectingId(null);
          setRejectReason("");
        },
      },
    );
  }

  if (isLoading) {
    return <p className="text-muted-foreground">読み込み中...</p>;
  }

  if (!pendingLeaves?.length) {
    return <p className="text-muted-foreground">承認待ちの申請はありません</p>;
  }

  return (
    <div className="overflow-x-auto rounded-lg border">
      <table className="w-full text-sm">
        <thead className="border-b bg-muted/50">
          <tr>
            <th className="px-4 py-2 text-left font-medium">申請者</th>
            <th className="px-4 py-2 text-left font-medium">期間</th>
            <th className="px-4 py-2 text-left font-medium">種類</th>
            <th className="px-4 py-2 text-right font-medium">日数</th>
            <th className="px-4 py-2 text-left font-medium">申請日</th>
            <th className="px-4 py-2 text-left font-medium">操作</th>
          </tr>
        </thead>
        <tbody>
          {pendingLeaves.map((leave) => (
            <tr key={leave.id} className="border-b last:border-0">
              <td className="px-4 py-2">{leave.requesterName}</td>
              <td className="px-4 py-2">{formatDateRange(leave.startDate, leave.endDate)}</td>
              <td className="px-4 py-2">{TYPE_LABELS[leave.leaveType]}</td>
              <td className="px-4 py-2 text-right">{leave.daysUsed}</td>
              <td className="px-4 py-2 text-muted-foreground">{leave.createdAt.slice(0, 10)}</td>
              <td className="px-4 py-2">
                {rejectingId === leave.id ? (
                  <div className="flex items-center gap-2">
                    <input
                      type="text"
                      value={rejectReason}
                      onChange={(e) => setRejectReason(e.target.value)}
                      placeholder="却下理由"
                      className="rounded border px-2 py-1 text-sm w-40"
                    />
                    <Button
                      size="sm"
                      variant="destructive"
                      disabled={!rejectReason.trim() || rejectMutation.isPending}
                      onClick={() => handleReject(leave.id, leave.version)}
                    >
                      確定
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      onClick={() => {
                        setRejectingId(null);
                        setRejectReason("");
                      }}
                    >
                      取消
                    </Button>
                  </div>
                ) : (
                  <div className="flex gap-2">
                    <Button
                      size="sm"
                      disabled={approveMutation.isPending}
                      onClick={() => handleApprove(leave.id, leave.version)}
                    >
                      承認
                    </Button>
                    <Button size="sm" variant="outline" onClick={() => setRejectingId(leave.id)}>
                      却下
                    </Button>
                  </div>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
