"use client";

import { LeaveRequestList } from "@/features/leave/LeaveRequestList";

export default function LeavesPage() {
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">有給休暇申請</h1>
      <LeaveRequestList />
    </div>
  );
}
