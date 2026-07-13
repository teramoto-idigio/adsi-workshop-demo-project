import { describe, expect, it } from "vitest";

/**
 * Issue #3: ログアウト後のリダイレクト先テスト
 *
 * useLogout は window.location.replace(withBasePath("/login")) を呼ぶべき。
 * router.push("/login") では SageMaker basePath が付与されず遷移しない。
 *
 * このテストは useLogout の実装を文字列レベルで検証し、
 * basePath 付きリダイレクトが使われていることを保証する。
 */
describe("useLogout 実装の検証 (Issue #3)", () => {
  it("onSettled で window.location.replace(withBasePath(...)) を使っていること", async () => {
    const source = await import("./useAuth?raw");
    const code =
      typeof source === "string" ? source : (source as { default: string }).default;

    expect(code).toContain("onSettled");
    expect(code).toContain("window.location.replace");
    expect(code).toContain("withBasePath");
    expect(code).not.toContain('router.push("/login")');
  });
});
