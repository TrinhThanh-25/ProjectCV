package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.example.demo.config.ApiIntegrationSupport;
import org.junit.jupiter.api.Test;

class IdempotencyOpenApiControllerIT extends ApiIntegrationSupport {
    @Test void protectedOperationsDocumentMandatoryKeysAndOriginalResponseSchemas() throws Exception {
        Long actor=identities.user();
        var response=mvc.perform(get("/v3/api-docs").cookie(accessToken(actor))).andExpect(status().isOk()).andReturn().getResponse();
        var paths=objectMapper.readTree(response.getContentAsString()).get("paths");
        String[][] operations={{"/api/me/cart/checkout","post"},{"/api/me/orders/{orderId}/pay","post"},
            {"/api/me/addresses","post"},{"/api/me/orders/{orderId}/items/{orderItemId}/review","post"},
            {"/api/auth/password","put"},{"/api/me/cart/items/{itemId}/change-variant","post"}};
        for(var entry:operations){
            var parameters=paths.get(entry[0]).get(entry[1]).get("parameters");
            boolean found=false;
            if(parameters!=null)for(var parameter:parameters){if("Idempotency-Key".equals(parameter.path("name").asText())){
                found=true;assertThat(parameter.path("required").asBoolean()).isTrue();
                assertThat(parameter.path("schema").path("maxLength").asInt()).isEqualTo(128);
            }}
            assertThat(found).as("mandatory header for %s",entry[0]).isTrue();
        }
        assertThat(paths.get("/api/me/cart/items/{itemId}/change-variant").get("post").path("responses").path("200").path("content").path("application/json").path("schema").path("$ref").asText())
            .endsWith("ChangeCartItemVariantResponse");
        assertThat(paths.get("/api/me/cart/items/{itemId}").get("put")).isNull();
    }
}
