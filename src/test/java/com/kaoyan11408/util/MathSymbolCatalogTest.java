package com.kaoyan11408.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class MathSymbolCatalogTest {
    private static List<MathSymbolCatalog.Item> allItems() {
        return MathSymbolCatalog.SECTIONS.stream()
                .flatMap(section -> section.items().stream())
                .toList();
    }

    private static MathSymbolCatalog.Item item(String label) {
        return allItems().stream()
                .filter(item -> item.label().equals(label))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少符号：" + label));
    }

    @Test
    void catalogCoversFunctionsIntegralsLimitsLinearAlgebraAndProbability() {
        List<String> labels = allItems().stream().map(MathSymbolCatalog.Item::label).toList();
        assertThat(MathSymbolCatalog.SECTIONS).extracting(MathSymbolCatalog.Section::title)
                .containsExactly("常用函数", "积分与上下限", "极限、级数与导数",
                        "线性代数", "概率统计", "关系、集合与几何", "希腊字母与上下标");
        assertThat(labels).contains(
                "sin", "cos", "tan", "cot", "sec", "csc",
                "arcsin", "arccos", "arctan", "arccot",
                "ln", "lg", "log", "exp", "lim", "max", "min", "√",
                "∫_{a}^{b}", "∫_{a}^{x}", "∫ 上下限", "∫_{a}^{+∞}", "∫_{-∞}^{+∞} f(x) dx",
                "∬_{D}", "∭_{Ω}", "∮_{L}", "∯_{Σ}",
                "∑_{n=1}^{∞}", "∑_{i=1}^{n}", "∂²z/∂x∂y",
                "A^T", "A^{-1}", "r(A)", "diag(λ₁,…,λₙ)",
                "P(A|B)", "Cov(X,Y)", "X∼N(μ,σ²)", "χ²", "Φ(x)",
                "≤", "≥", "∈", "∩", "∀", "⇒", "⊥", "∠",
                "α", "θ", "λ", "π", "Ω", "²", "ₙ"
        );
        assertThat(allItems().size()).isGreaterThan(150);
    }

    @Test
    void functionAndIntegralTemplatesPlaceCaretOrSelectPlaceholder() {
        MathSymbolCatalog.Item sine = item("sin");
        assertThat(sine.insertion()).isEqualTo("sin()");
        assertThat(sine.selectionStart()).isEqualTo(4);
        assertThat(sine.selectionEnd()).isEqualTo(4);

        MathSymbolCatalog.Item integral = item("∫_{a}^{b}");
        assertThat(integral.insertion()).isEqualTo("∫_{a}^{b} f(x) dx");
        assertThat(integral.insertion().substring(
                integral.selectionStart(), integral.selectionEnd())).isEqualTo("a");

        MathSymbolCatalog.Item emptyBounds = item("∫ 上下限");
        assertThat(emptyBounds.insertion()).isEqualTo("∫_{}^{} f(x) dx");
        assertThat(emptyBounds.selectionStart()).isEqualTo(3);
        assertThat(emptyBounds.selectionEnd()).isEqualTo(3);
    }

    @Test
    void everySectionHasValidItems() {
        for (MathSymbolCatalog.Section section : MathSymbolCatalog.SECTIONS) {
            assertThat(section.items()).as(section.title()).isNotEmpty();
            for (MathSymbolCatalog.Item item : section.items()) {
                assertThat(item.label()).isNotBlank();
                assertThat(item.insertion()).isNotBlank();
                assertThat(item.selectionStart()).isGreaterThanOrEqualTo(-1);
                assertThat(item.selectionEnd()).isBetween(item.selectionStart(), item.insertion().length());
            }
        }
    }
}
