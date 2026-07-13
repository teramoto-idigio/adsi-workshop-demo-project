import { render, within } from "@testing-library/react";
import { createElement } from "react";
import { type Mock, beforeEach, describe, expect, it, vi } from "vitest";
import { ClockButtons } from "./ClockButtons";
import { useClockIn, useClockOut, useTodayStatus } from "./useAttendance";

vi.mock("./useAttendance", () => ({
  useTodayStatus: vi.fn(),
  useClockIn: vi.fn(),
  useClockOut: vi.fn(),
}));

vi.mock("@/components/ui/skeleton", () => ({
  Skeleton: (props: Record<string, unknown>) =>
    createElement("div", { "data-testid": "skeleton", ...props }),
}));

const mockClockInMutate = vi.fn();
const mockClockOutMutate = vi.fn();

function setupMocks(
  status: "NOT_CLOCKED_IN" | "CLOCKED_IN" | "CLOCKED_OUT",
  options: { clockInPending?: boolean; clockOutPending?: boolean } = {},
) {
  (useTodayStatus as Mock).mockReturnValue({
    data: { status, records: [] },
    isLoading: false,
  });
  (useClockIn as Mock).mockReturnValue({
    mutate: mockClockInMutate,
    isPending: options.clockInPending ?? false,
  });
  (useClockOut as Mock).mockReturnValue({
    mutate: mockClockOutMutate,
    isPending: options.clockOutPending ?? false,
  });
}

describe("ClockButtons", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe("Issue #2: 出勤打刻後に再度出勤ボタンが押せる・退勤ボタンが押せない", () => {
    it("勤務中(CLOCKED_IN)のとき出勤ボタンは無効であること", () => {
      setupMocks("CLOCKED_IN");
      const { container } = render(<ClockButtons />);
      const view = within(container);

      const clockInButton = view.getByRole("button", { name: /出勤/ });
      expect(clockInButton).toBeDisabled();
    });

    it("勤務中(CLOCKED_IN)のとき退勤ボタンは有効であること", () => {
      setupMocks("CLOCKED_IN");
      const { container } = render(<ClockButtons />);
      const view = within(container);

      const clockOutButton = view.getByRole("button", { name: /退勤/ });
      expect(clockOutButton).toBeEnabled();
    });

    it("未出勤(NOT_CLOCKED_IN)のとき出勤ボタンは有効であること", () => {
      setupMocks("NOT_CLOCKED_IN");
      const { container } = render(<ClockButtons />);
      const view = within(container);

      const clockInButton = view.getByRole("button", { name: /出勤/ });
      expect(clockInButton).toBeEnabled();
    });

    it("未出勤(NOT_CLOCKED_IN)のとき退勤ボタンは無効であること", () => {
      setupMocks("NOT_CLOCKED_IN");
      const { container } = render(<ClockButtons />);
      const view = within(container);

      const clockOutButton = view.getByRole("button", { name: /退勤/ });
      expect(clockOutButton).toBeDisabled();
    });

    it("退勤済み(CLOCKED_OUT)のとき両方のボタンが無効であること", () => {
      setupMocks("CLOCKED_OUT");
      const { container } = render(<ClockButtons />);
      const view = within(container);

      const clockInButton = view.getByRole("button", { name: /出勤/ });
      const clockOutButton = view.getByRole("button", { name: /退勤/ });
      expect(clockInButton).toBeDisabled();
      expect(clockOutButton).toBeDisabled();
    });
  });
});
