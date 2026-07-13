"use client";

import { ClockButtons } from "@/features/attendance/ClockButtons";
import { TodayRecords } from "@/features/attendance/TodayRecords";
import { useAuth } from "@/features/auth/useAuth";

function BearIllustration() {
  return (
    <svg viewBox="0 0 200 200" className="w-32 h-32 mx-auto" aria-label="クマのイラスト">
      {/* 耳 */}
      <circle cx="65" cy="55" r="25" fill="#8B5E3C" />
      <circle cx="135" cy="55" r="25" fill="#8B5E3C" />
      <circle cx="65" cy="55" r="15" fill="#D4A574" />
      <circle cx="135" cy="55" r="15" fill="#D4A574" />
      {/* 顔 */}
      <circle cx="100" cy="110" r="55" fill="#8B5E3C" />
      {/* 口まわり */}
      <ellipse cx="100" cy="130" rx="30" ry="25" fill="#D4A574" />
      {/* 目 */}
      <circle cx="80" cy="100" r="7" fill="#2C1810" />
      <circle cx="120" cy="100" r="7" fill="#2C1810" />
      <circle cx="82" cy="97" r="3" fill="#FFFFFF" />
      <circle cx="122" cy="97" r="3" fill="#FFFFFF" />
      {/* 鼻 */}
      <ellipse cx="100" cy="120" rx="8" ry="6" fill="#2C1810" />
      {/* 口 */}
      <path
        d="M 93 130 Q 100 140 107 130"
        stroke="#2C1810"
        strokeWidth="2"
        fill="none"
        strokeLinecap="round"
      />
      {/* ほっぺ */}
      <circle cx="70" cy="115" r="8" fill="#E8A0A0" opacity="0.5" />
      <circle cx="130" cy="115" r="8" fill="#E8A0A0" opacity="0.5" />
    </svg>
  );
}

export default function DashboardPage() {
  const { user } = useAuth();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold">ダッシュボード</h1>
        {user && (
          <p className="text-muted-foreground mt-1">
            {user.departmentName} / <span className="font-medium text-foreground">{user.name}</span>
          </p>
        )}
      </div>
      <BearIllustration />
      <ClockButtons />
      <TodayRecords />
    </div>
  );
}
