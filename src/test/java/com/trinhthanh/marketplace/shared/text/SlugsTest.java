package com.trinhthanh.marketplace.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SlugsTest {

    @Test
    @DisplayName("Diacritics are dropped and đ becomes d")
    void diacriticsAndD() {
        assertThat(Slugs.base("Cửa Hàng Đẹp", "shop")).isEqualTo("cua-hang-dep");
    }

    @Test
    @DisplayName("Punctuation and separators fold into single dashes, trimmed at both ends")
    void punctuationAndSeparators() {
        assertThat(Slugs.base("  --Hello,   World!! & Co.__ ", "shop")).isEqualTo("hello-world-co");
    }

    @Test
    @DisplayName("A name with no ASCII letters or digits gives 'shop'")
    void noLetters() {
        assertThat(Slugs.base("日本語 !!!", "shop")).isEqualTo("shop");
    }

    @Test
    @DisplayName("A name with no ASCII letters or digits gives the fallback word given")
    void fallbackWord() {
        assertThat(Slugs.base("!!!", "product")).isEqualTo("product");
    }

    @Test
    @DisplayName("A long name is cut to 100 characters at a dash boundary")
    void length() {
        String name = "abcdefghi ".repeat(20);
        String slug = Slugs.base(name, "shop");
        assertThat(slug).hasSizeLessThanOrEqualTo(100).doesNotEndWith("-");
        assertThat(slug).isEqualTo("abcdefghi-".repeat(10).substring(0, 99));
        assertThat(Slugs.base("a".repeat(150), "shop")).hasSize(100);
    }

    @Test
    @DisplayName("The lowest free suffix is chosen")
    void suffix() {
        assertThat(Slugs.lowestFree("a", List.of())).isEqualTo("a");
        assertThat(Slugs.lowestFree("a", List.of("a"))).isEqualTo("a-2");
        assertThat(Slugs.lowestFree("a", List.of("a", "a-2", "a-4"))).isEqualTo("a-3");
    }
}
