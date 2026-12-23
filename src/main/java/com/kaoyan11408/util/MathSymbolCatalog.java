package com.kaoyan11408.util;

import java.util.List;

/** 数学常用的符号、函数和可填空模板，按用途分组。 */
public final class MathSymbolCatalog {
    private MathSymbolCatalog() {
    }

    public record Item(String label, String insertion, int selectionStart, int selectionEnd) {
        public Item {
            if (label == null || label.isBlank() || insertion == null || insertion.isEmpty()) {
                throw new IllegalArgumentException("符号名称和插入内容不能为空");
            }
            if (selectionStart < -1 || selectionEnd < selectionStart
                    || selectionEnd > insertion.length()) {
                throw new IllegalArgumentException("符号占位范围不合法：" + label);
            }
        }

        public boolean placesCaret() {
            return selectionStart >= 0;
        }
    }

    public record Section(String title, List<Item> items) {
        public Section {
            items = List.copyOf(items);
        }
    }

    public static final List<Section> SECTIONS = List.of(
            new Section("常用函数", List.of(
                    func("sin"), func("cos"), func("tan"), func("cot"),
                    func("sec"), func("csc"), func("arcsin"), func("arccos"),
                    func("arctan"), func("arccot"), func("sinh"), func("cosh"),
                    func("tanh"), func("ln"), func("lg"), func("log"),
                    func("exp"), func("max"), func("min"), func("sgn"),
                    func("det"), func("rank"), func("tr"), func("f"), func("g"),
                    text("√"), text("√x")
            )),
            new Section("积分与上下限", List.of(
                    text("∫"), text("∬"), text("∭"), text("∮"), text("∯"),
                    template("∫_{a}^{b}", "∫_{a}^{b} f(x) dx", 3, 4),
                    template("∫_{a}^{x}", "∫_{a}^{x} f(t) dt", 3, 4),
                    template("∫ 上下限", "∫_{}^{} f(x) dx", 3, 3),
                    template("∫_{a}^{+∞}", "∫_{a}^{+∞} f(x) dx", 3, 4),
                    text("∫_{-∞}^{+∞} f(x) dx"),
                    template("∬_{D}", "∬_{D} f(x,y) dσ", 3, 4),
                    template("∭_{Ω}", "∭_{Ω} f(x,y,z) dV", 3, 4),
                    template("∮_{L}", "∮_{L} P dx + Q dy", 3, 4),
                    template("∯_{Σ}", "∯_{Σ} P dy dz + Q dz dx + R dx dy", 3, 4),
                    text("dσ"), text("dS"), text("dV"), text("dx"), text("dy"), text("dz")
            )),
            new Section("极限、级数与导数", List.of(
                    text("lim"), text("lim_{x→0}"), text("lim_{x→∞}"), text("lim_{n→∞}"),
                    text("∑_{n=1}^{∞}"), text("∑_{i=1}^{n}"), text("∑"), text("∏_{i=1}^{n}"),
                    text("∏"), text("∞"), text("→"), text("∂"), text("∇"), text("Δ"),
                    text("dy/dx"), text("d²y/dx²"), text("∂z/∂x"), text("∂²z/∂x∂y"),
                    text("y'"), text("y''"), text("Δx"), text("Δy"), text("n→∞"), text("x→x₀")
            )),
            new Section("线性代数", List.of(
                    text("A^T"), text("A^{-1}"), text("A^*"), text("r(A)"), text("|A|"),
                    text("tr(A)"), text("A_{m×n}"), text("a_{ij}"), text("diag(λ₁,…,λₙ)"),
                    text("α^T β"), text("(α,β)"), text("Ax=0"), text("Ax=b"),
                    text("λE-A"), text("|λE-A|"), text("α₁,α₂,…,αₙ"), text("≅")
            )),
            new Section("概率统计", List.of(
                    func("P"), text("P(A)"), text("P(A|B)"), text("P(AB)"), text("P(A∪B)"),
                    text("E(X)"), text("D(X)"), text("Cov(X,Y)"), text("ρ_{XY}"),
                    text("X∼N(μ,σ²)"), text("X∼B(n,p)"), text("X∼P(λ)"), text("X∼U(a,b)"),
                    text("X∼E(λ)"), text("X∼χ²(n)"), text("X̄"), text("S²"), text("χ²"),
                    text("Φ(x)"), text("φ(x)"), text("f(x;θ)"), text("F(x)"),
                    text("L(θ)"), text("E(θ)"), text("D(θ)")
            )),
            new Section("关系、集合与几何", List.of(
                    text("≤"), text("≥"), text("≠"), text("≈"), text("≡"), text("∼"),
                    text("∈"), text("∉"), text("⊂"), text("⊆"), text("⊃"), text("⊇"),
                    text("∪"), text("∩"), text("∅"), text("∖"), text("∀"), text("∃"),
                    text("⇒"), text("⇔"), text("→"), text("↔"), text("±"), text("∓"),
                    text("×"), text("÷"), text("·"), text("∥"), text("⊥"), text("∠"),
                    text("°"), text("△"), text("∴"), text("∵"), text("⌊x⌋"), text("⌈x⌉")
            )),
            new Section("希腊字母与上下标", List.of(
                    text("α"), text("β"), text("γ"), text("δ"), text("ε"), text("ζ"),
                    text("η"), text("θ"), text("ι"), text("κ"), text("λ"), text("μ"),
                    text("ν"), text("ξ"), text("π"), text("ρ"), text("σ"), text("τ"),
                    text("υ"), text("φ"), text("χ"), text("ψ"), text("ω"),
                    text("Γ"), text("Δ"), text("Θ"), text("Λ"), text("Ξ"), text("Π"),
                    text("Σ"), text("Φ"), text("Ψ"), text("Ω"),
                    text("⁰"), text("¹"), text("²"), text("³"), text("⁴"), text("⁵"),
                    text("⁶"), text("⁷"), text("⁸"), text("⁹"), text("ⁿ"), text("⁺"),
                    text("⁻"), text("⁽"), text("⁾"), text("ᵃ"), text("ᵇ"), text("ˣ"),
                    text("ʸ"), text("₀"), text("₁"), text("₂"), text("₃"), text("₄"),
                    text("₅"), text("₆"), text("₇"), text("₈"), text("₉"), text("ₙ"),
                    text("ₓ"), text("ᵢ"), text("ⱼ"), text("x²"), text("x³"), text("e^x"),
                    text("x_n"), text("x_{n+1}")
            ))
    );

    private static Item func(String name) {
        String insertion = name + "()";
        int inside = name.length() + 1;
        return new Item(name, insertion, inside, inside);
    }

    private static Item text(String value) {
        return new Item(value, value, -1, -1);
    }

    private static Item template(String label, String insertion, int start, int end) {
        return new Item(label, insertion, start, end);
    }
}
