package com.trinhthanh.marketplace.shop.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ShopSlugsTest {

    @Test
    @DisplayName("Diacritics are dropped and đ becomes d")
    void diacriticsAndD() {
        assertThat(ShopSlugs.base("Cửa Hàng Đẹp")).isEqualTo("cua-hang-dep");
    }

    @Test
    @DisplayName("Punctuation and separators fold into single dashes, trimmed at both ends")
    void punctuationAndSeparators() {
        assertThat(ShopSlugs.base("  --Hello,   World!! & Co.__ ")).isEqualTo("hello-world-co");
    }

    @Test
    @DisplayName("A name with no ASCII letters or digits gives 'shop'")
    void noLetters() {
        assertThat(ShopSlugs.base("日本語 !!!")).isEqualTo("shop");
    }

    @Test
    @DisplayName("A long name is cut to 100 characters at a dash boundary")
    void length() {
        String name = "abcdefghi ".repeat(20);
        String slug = ShopSlugs.base(name);
        assertThat(slug).hasSizeLessThanOrEqualTo(100).doesNotEndWith("-");
        assertThat(slug).isEqualTo("abcdefghi-".repeat(10).substring(0, 99));
        assertThat(ShopSlugs.base("a".repeat(150))).hasSize(100);
    }

    @Test
    @DisplayName("The lowest free suffix is chosen")
    void suffix() {
        assertThat(ShopSlugs.lowestFree("a", List.of())).isEqualTo("a");
        assertThat(ShopSlugs.lowestFree("a", List.of("a"))).isEqualTo("a-2");
        assertThat(ShopSlugs.lowestFree("a", List.of("a", "a-2", "a-4"))).isEqualTo("a-3");
    }
}
