"use client";

import { useRouter } from "next/navigation";
import { type FormEvent, useMemo, useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useAuth } from "@/features/auth/useAuth";
import type { LeaveType } from "./leave-api";
import { useCreateLeave, useLeaveBalance } from "./useLeaves";

const LEAVE_TYPE_LABELS: Record<LeaveType, string> = {
  FULL_DAY: "全日",
  AM_HALF: "AM休",
  PM_HALF: "PM休",
};

export function LeaveRequestForm() {
  const router = useRouter();
  const { user } = useAuth();
  const createMutation = useCreateLeave();
  const { data: balance } = useLeaveBalance();

  const [leaveType, setLeaveType] = useState<LeaveType>("FULL_DAY");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");

  const isHalfDay = leaveType === "AM_HALF" || leaveType === "PM_HALF";

  const daysUsed = useMemo(() => {
    if (!startDate) return 0;
    if (isHalfDay) return 0.5;
    if (!endDate) return 0;
    const start = new Date(startDate);
    const end = new Date(endDate);
    const diff = (end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24) + 1;
    return diff > 0 ? diff : 0;
  }, [startDate, endDate, isHalfDay]);

  const currentBalance = balance?.annualLeaveBalance ?? 0;
  const remainingAfter = currentBalance - daysUsed;

  const isValid = startDate && (isHalfDay || endDate) && daysUsed > 0 && remainingAfter >= 0;

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!isValid || !user) return;

    createMutation.mutate(
      {
        requesterId: user.id,
        startDate,
        endDate: isHalfDay ? startDate : endDate,
        leaveType,
      },
      {
        onSuccess: () => {
          router.push("/leaves");
        },
      },
    );
  }

  return (
    <form onSubmit={handleSubmit} className="max-w-md space-y-6">
      <div className="space-y-2">
        <Label>種類</Label>
        <div className="flex gap-4">
          {(Object.entries(LEAVE_TYPE_LABELS) as [LeaveType, string][]).map(([value, label]) => (
            <label key={value} className="flex items-center gap-1.5">
              <input
                type="radio"
                name="leaveType"
                value={value}
                checked={leaveType === value}
                onChange={() => setLeaveType(value)}
                className="accent-primary"
              />
              <span className="text-sm">{label}</span>
            </label>
          ))}
        </div>
      </div>

      <div className="space-y-2">
        <Label htmlFor="startDate">{isHalfDay ? "対象日" : "開始日"}</Label>
        <Input
          id="startDate"
          type="date"
          value={startDate}
          onChange={(e) => setStartDate(e.target.value)}
          required
        />
      </div>

      {!isHalfDay && (
        <div className="space-y-2">
          <Label htmlFor="endDate">終了日</Label>
          <Input
            id="endDate"
            type="date"
            value={endDate}
            min={startDate}
            onChange={(e) => setEndDate(e.target.value)}
            required
          />
        </div>
      )}

      <div className="rounded-lg border p-4 space-y-1 text-sm">
        <div className="flex justify-between">
          <span className="text-muted-foreground">消費日数</span>
          <span className="font-medium">{daysUsed} 日</span>
        </div>
        <div className="flex justify-between">
          <span className="text-muted-foreground">残日数</span>
          <span className="font-medium">
            {currentBalance} 日 → {remainingAfter >= 0 ? remainingAfter : "不足"} 日
          </span>
        </div>
      </div>

      <div className="flex gap-2">
        <Button type="submit" disabled={!isValid || createMutation.isPending}>
          {createMutation.isPending ? "送信中..." : "申請する"}
        </Button>
        <Button type="button" variant="outline" onClick={() => router.push("/leaves")}>
          キャンセル
        </Button>
      </div>
    </form>
  );
}
