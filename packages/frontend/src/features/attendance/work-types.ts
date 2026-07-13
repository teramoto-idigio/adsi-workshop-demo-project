export const WORK_TYPE_OPTIONS = [
  "直行直帰",
  "直行",
  "直帰",
  "遅刻",
  "リモート勤務",
  "常駐",
  "国内出張",
  "海外出張",
] as const;

export type WorkType = (typeof WORK_TYPE_OPTIONS)[number];
