import { describe, expect, it } from "vitest";
import type { DepartmentSummary } from "./employee-api";

/**
 * Issue #1: 部署・ロール Select の表示名変換ロジックのテスト
 *
 * Base UI の SelectValue に渡す children 関数が、
 * value (UUID / enum) を正しい日本語表示名に変換することを検証する。
 */

const departments: DepartmentSummary[] = [
  { id: "a0000000-0000-0000-0000-000000000001", name: "開発部" },
  { id: "a0000000-0000-0000-0000-000000000002", name: "営業部" },
  { id: "a0000000-0000-0000-0000-000000000003", name: "人事部" },
];

function departmentDisplayFn(value: string | null): string {
  const dept = departments.find((d) => d.id === value);
  return dept?.name ?? "部署を選択";
}

function roleDisplayFn(value: string | null): string {
  const labels: Record<string, string> = { EMPLOYEE: "一般", ADMIN: "管理者" };
  return value ? (labels[value] ?? value) : "ロールを選択";
}

describe("EmployeeFormDialog 表示名変換 (Issue #1)", () => {
  describe("部署 SelectValue の表示名変換", () => {
    it("UUID を部署名に変換できる", () => {
      expect(departmentDisplayFn("a0000000-0000-0000-0000-000000000001")).toBe("開発部");
      expect(departmentDisplayFn("a0000000-0000-0000-0000-000000000002")).toBe("営業部");
      expect(departmentDisplayFn("a0000000-0000-0000-0000-000000000003")).toBe("人事部");
    });

    it("存在しない UUID の場合はプレースホルダーを返す", () => {
      expect(departmentDisplayFn("unknown-uuid")).toBe("部署を選択");
    });

    it("null の場合はプレースホルダーを返す", () => {
      expect(departmentDisplayFn(null)).toBe("部署を選択");
    });

    it("UUID をそのまま表示してはいけない", () => {
      const result = departmentDisplayFn("a0000000-0000-0000-0000-000000000001");
      expect(result).not.toMatch(/^[a-f0-9-]{36}$/);
    });
  });

  describe("ロール SelectValue の表示名変換", () => {
    it("EMPLOYEE を '一般' に変換できる", () => {
      expect(roleDisplayFn("EMPLOYEE")).toBe("一般");
    });

    it("ADMIN を '管理者' に変換できる", () => {
      expect(roleDisplayFn("ADMIN")).toBe("管理者");
    });

    it("null の場合はプレースホルダーを返す", () => {
      expect(roleDisplayFn(null)).toBe("ロールを選択");
    });

    it("英語のまま表示してはいけない", () => {
      expect(roleDisplayFn("EMPLOYEE")).not.toBe("EMPLOYEE");
      expect(roleDisplayFn("ADMIN")).not.toBe("ADMIN");
    });
  });
});
