package com.trinhthanh.marketplace.platform.internal.paging;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.platform.internal.error.ProblemDetailsAdvice;
import com.trinhthanh.marketplace.testsupport.ProbeController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PagingArgumentResolverTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProbeController(null))
                .setControllerAdvice(new ProblemDetailsAdvice())
                .setCustomArgumentResolvers(new PagingArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("Absent offset parameters default to page 0 and size 20")
    void offsetDefaults() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/offset-page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    @DisplayName("Valid offset parameters are bound, and the largest size is 100")
    void offsetBound() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/offset-page").param("page", "3").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    @DisplayName("Keyset parameters are bound with the default size, and a blank cursor means the first page")
    void keysetBound() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/keyset-page").param("cursor", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cursor").value("abc"))
                .andExpect(jsonPath("$.size").value(20));
        mvc.perform(get("/api/v1/me/keyset-page").param("cursor", " ").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cursor").doesNotExist())
                .andExpect(jsonPath("$.size").value(1));
    }

    @ParameterizedTest(name = "page={0} size={1} is rejected on {2}")
    @CsvSource({
        "-1,20,page",
        "0,0,size",
        "0,101,size",
        "0,-5,size",
        "0,99999999999,size",
        "-1,0,page",
        "2147483648,20,page",
        "9999999999,20,page",
    })
    @DisplayName("An out-of-range offset page or size is 400 VALIDATION_FAILED naming the field")
    void offsetOutOfRange(String page, String size, String field) throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/offset-page").param("page", page).param("size", size))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.errors[?(@.field == '" + field + "')]").isNotEmpty());
    }

    @Test
    @DisplayName("An out-of-range keyset size is 400 VALIDATION_FAILED")
    void keysetOutOfRange() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/keyset-page").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value("must be between 1 and 100"));
    }

    @Test
    @DisplayName("A page or size that is not a whole number is 400 MALFORMED_REQUEST")
    void notANumber() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/me/offset-page").param("size", "lots"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        mvc.perform(get("/api/v1/me/offset-page").param("page", "1.5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}
