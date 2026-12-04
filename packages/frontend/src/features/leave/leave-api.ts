import { apiClient } from "@/lib/api-client";

export type LeaveType = "FULL_DAY" | "AM_HALF" | "PM_HALF";
export type LeaveStatus = "PENDING" | "APPROVED" | "REJECTED";

export interface LeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  daysUsed: number;
  status: LeaveStatus;
  approverName: string | null;
  rejectReason: string | null;
  version: number;
  createdAt: string;
}

export interface PendingLeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  daysUsed: number;
  version: number;
  createdAt: string;
}

export interface LeaveCreateRequest {
  requesterId: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
}

export interface LeaveBalanceResponse {
  employeeId: string;
  annualLeaveBalance: number;
}

export function createLeave(request: LeaveCreateRequest): Promise<LeaveResponse> {
  return apiClient.post<LeaveResponse>("/api/leaves", request);
}

export function fetchLeaves(requesterId: string, status?: LeaveStatus): Promise<LeaveResponse[]> {
  const params = new URLSearchParams({ requesterId });
  if (status) {
    params.set("status", status);
  }
  return apiClient.get<LeaveResponse[]>(`/api/leaves?${params.toString()}`);
}

export function fetchPendingLeaves(managerId: string): Promise<PendingLeaveResponse[]> {
  return apiClient.get<PendingLeaveResponse[]>(`/api/leaves/pending?managerId=${managerId}`);
}

export function approveLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/approve?approverId=${approverId}&version=${version}`,
  );
}

export function rejectLeave(
  id: string,
  approverId: string,
  reason: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(`/api/leaves/${id}/reject?approverId=${approverId}`, {
    reason,
    version,
  });
}

export function fetchLeaveBalance(employeeId: string): Promise<LeaveBalanceResponse> {
  return apiClient.get<LeaveBalanceResponse>(`/api/leaves/balance?employeeId=${employeeId}`);
}
