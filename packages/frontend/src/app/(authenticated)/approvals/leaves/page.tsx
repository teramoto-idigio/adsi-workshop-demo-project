"use client";

import { useAuth } from "@/features/auth/useAuth";
import { PendingLeaveList } from "@/features/leave/PendingLeaveList";

export default function ApprovalsLeavesPage() {
  const { user } = useAuth();

  if (!user?.isManager) {
    return (
      <div className="flex items-center justify-center min-h-[400px]">
        <p className="text-muted-foreground">このページを閲覧する権限がありません</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">有給休暇 承認待ち</h1>
      <PendingLeaveList />
    </div>
  );
}
