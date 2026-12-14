package com.trinhthanh.marketplace.catalog.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The public Category tree (catalog-and-stock, ticket 01, story 1). */
@IntegrationTest
@AutoConfigureMockMvc
class CategoryTreeIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    CategoryTreeIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    private String tree(@Nullable String authorization) throws Exception {
        var request = get("/api/v1/categories");
        if (authorization != null) {
            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("Anyone reads the whole tree: ordered, nested at most 3 levels, every seeded Category once")
    void anonymousReadsWholeTree() throws Exception {
        // when
        String body = tree(null);

        // then
        List<Map<String, Object>> roots = JsonPath.read(body, "$");
        assertThat(roots).hasSizeBetween(6, 10);
        Set<String> seen = new HashSet<>();
        int[] leaves = {0};
        walk(roots, 1, seen, leaves);
        assertThat(leaves[0]).isBetween(30, 50);
        int seeded = Objects.requireNonNull(jdbc.queryForObject("select count(*) from categories", Integer.class));
        assertThat(seen).hasSize(seeded);
        List<String> rootIds = new ArrayList<>(jdbc.queryForList(
                "select id::text from categories where parent_id is null order by position", String.class));
        assertThat(roots.stream().map(r -> (String) r.get("id")).toList()).isEqualTo(rootIds);
        assertThat(seen).contains(SeededCategories.ROOT.toString(), SeededCategories.LEAF.toString());
    }

    @SuppressWarnings("unchecked")
    private static void walk(List<Map<String, Object>> nodes, int depth, Set<String> seen, int[] leaves) {
        for (Map<String, Object> node : nodes) {
            assertThat(depth).isLessThanOrEqualTo(3);
            assertThat(seen.add((String) node.get("id")))
                    .as("each Category once")
                    .isTrue();
            assertThat((String) node.get("name")).isNotBlank();
            List<Map<String, Object>> children =
                    Objects.requireNonNull((List<Map<String, Object>>) node.get("children"));
            if (children.isEmpty()) {
                leaves[0]++;
            }
            walk(children, depth + 1, seen, leaves);
        }
    }

    @Test
    @DisplayName("A signed-in caller reads the same tree")
    void signedInReadsSameTree() throws Exception {
        // given
        Tokens user = AuthSupport.registerMobile(mvc);

        // when / then
        assertThat(tree(user.bearer())).isEqualTo(tree(null));
    }

    @Test
    @DisplayName("The tree costs the same number of queries however many Categories there are")
    void treeRunsConstantQueries() throws Exception {
        // given
        int before = QueryCounter.count(() -> tree(null));
        jdbc.update(
                "insert into categories (id, parent_id, name, position) values (gen_random_uuid(), ?::uuid, 'Extra', 99)",
                SeededCategories.LEAF.toString());

        try {
            // when
            int after = QueryCounter.count(() -> tree(null));

            // then
            assertThat(after).isEqualTo(before);
        } finally {
            // categories is reference data: the between-test truncation keeps it, so remove the extra row here
            jdbc.update("delete from categories where name = 'Extra'");
        }
    }
}
