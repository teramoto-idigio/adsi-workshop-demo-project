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
) {
  (useTodayStatus as Mock).mockReturnValue({
    data: { status, records: [] },
    isLoading: false,
  });
  (useClockIn as Mock).mockReturnValue({
    mutate: mockClockInMutate,
    isPending: false,
  });
  (useClockOut as Mock).mockReturnValue({
    mutate: mockClockOutMutate,
    isPending: false,
  });
}

describe("ClockButtons メモ機能 (Issue #8)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("勤務種別のプルダウンが表示される", () => {
    setupMocks("NOT_CLOCKED_IN");
    const { container } = render(<ClockButtons />);

    const select = container.querySelector("[data-testid='work-type-select']");
    expect(select).toBeInTheDocument();
  });

  it("メモのテキストエリアが表示される", () => {
    setupMocks("NOT_CLOCKED_IN");
    const { container } = render(<ClockButtons />);

    const textarea = container.querySelector("textarea[placeholder*='メモ']");
    expect(textarea).toBeInTheDocument();
  });

  it("勤務種別の選択肢が正しい", () => {
    setupMocks("NOT_CLOCKED_IN");
    const { container } = render(<ClockButtons />);
    const view = within(container);

    const options = container.querySelectorAll("[data-testid='work-type-select'] option");
    const optionTexts = Array.from(options).map((o) => o.textContent);
    expect(optionTexts).toContain("直行直帰");
    expect(optionTexts).toContain("リモート勤務");
    expect(optionTexts).toContain("国内出張");
  });

  it("出勤ボタン押下時にメモが渡される", async () => {
    setupMocks("NOT_CLOCKED_IN");
    const { container } = render(<ClockButtons />);
    const view = within(container);
    const userEvent = (await import("@testing-library/user-event")).default;
    const user = userEvent.setup();

    const select = container.querySelector("[data-testid='work-type-select']") as HTMLSelectElement;
    const textarea = container.querySelector("textarea") as HTMLTextAreaElement;

    await user.selectOptions(select, "リモート勤務");
    await user.type(textarea, "自宅から作業");
    await user.click(view.getByRole("button", { name: /出勤/ }));

    expect(mockClockInMutate).toHaveBeenCalledWith({
      workType: "リモート勤務",
      memo: "自宅から作業",
    });
  });

  it("メモは200文字以内に制限される", () => {
    setupMocks("NOT_CLOCKED_IN");
    const { container } = render(<ClockButtons />);

    const textarea = container.querySelector("textarea") as HTMLTextAreaElement;
    expect(textarea).toHaveAttribute("maxLength", "200");
  });
});
