package com.oigit.admin.boot.openapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class TableSortOpenApiTests {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;

    @Test
    void exposesStableTableSortContracts() throws Exception {
        String json = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var root = mapper.readTree(json);
        Map.of(
                "get", "getTableSort",
                "save", "saveTableSort",
                "clear", "clearTableSort"
        ).forEach((path, operationId) -> assertThat(
                root.path("paths").path("/api/system/table-sort/" + path).path("post").path("operationId").asText())
                .isEqualTo(operationId));

        var saveSchema = root.path("components").path("schemas").path("TableSortSaveReqDTO");
        assertThat(saveSchema.path("properties").path("sorting").path("type").asText()).isEqualTo("array");
        assertThat(saveSchema.path("properties").path("sorting").path("items").path("$ref").asText())
                .isEqualTo("#/components/schemas/TableSortItemReqDTO");
        assertThat(saveSchema.path("required")).anySatisfy(node -> assertThat(node.asText()).isEqualTo("sorting"));

        var itemSchema = root.path("components").path("schemas").path("TableSortItemReqDTO");
        assertThat(itemSchema.path("properties").path("id").path("type").asText()).isEqualTo("string");
        assertThat(itemSchema.path("properties").path("id").path("pattern").asText()).isEqualTo("\\S{1,128}");
        assertThat(itemSchema.path("properties").path("desc").path("type").asText()).isEqualTo("boolean");
        assertThat(itemSchema.path("properties").path("desc").has("pattern")).isFalse();
        assertThat(itemSchema.path("required"))
                .extracting(node -> node.asText())
                .containsExactlyInAnyOrder("id", "desc");

        var responseSchema = root.path("components").path("schemas").path("TableSortRspDTO");
        assertThat(responseSchema.path("properties").path("saved").path("type").asText()).isEqualTo("boolean");
        assertThat(responseSchema.path("properties").path("version").path("nullable").asBoolean()).isTrue();
        assertThat(responseSchema.path("properties").path("sorting").path("type").asText()).isEqualTo("array");

        Map.of(
                "get", "getTableColumnOrder",
                "save", "saveTableColumnOrder",
                "clear", "clearTableColumnOrder"
        ).forEach((path, operationId) -> assertThat(root.path("paths")
                .path("/api/system/table-column-order/" + path)
                .path("post")
                .path("operationId")
                .asText()).isEqualTo(operationId));
        var columnOrderSchema = root.path("components").path("schemas").path("TableColumnOrderSaveReqDTO");
        assertThat(columnOrderSchema.path("properties").path("columnOrder").path("type").asText()).isEqualTo("array");
        assertThat(columnOrderSchema.path("properties").path("columnOrder").path("items").path("type").asText())
                .isEqualTo("string");
        assertThat(columnOrderSchema.path("properties").path("layoutVersion").path("type").asText()).isEqualTo("integer");
        var columnOrderResponse = root.path("components").path("schemas").path("TableColumnOrderRspDTO");
        assertThat(columnOrderResponse.path("properties").path("saved").path("type").asText()).isEqualTo("boolean");
        assertThat(columnOrderResponse.path("properties").path("columnOrder").path("type").asText()).isEqualTo("array");
        assertThat(columnOrderResponse.path("properties").path("layoutVersion").path("nullable").asBoolean()).isTrue();

        Map.of(
                "get", "getTableColumnVisibility",
                "save", "saveTableColumnVisibility",
                "clear", "clearTableColumnVisibility"
        ).forEach((path, operationId) -> assertThat(root.path("paths")
                .path("/api/system/table-column-visibility/" + path)
                .path("post")
                .path("operationId")
                .asText()).isEqualTo(operationId));
        var visibilitySaveSchema = root.path("components").path("schemas").path("TableColumnVisibilitySaveReqDTO");
        assertThat(visibilitySaveSchema.path("properties").path("visibility").path("type").asText())
                .isEqualTo("array");
        assertThat(visibilitySaveSchema.path("properties").path("visibility").path("items").path("$ref").asText())
                .isEqualTo("#/components/schemas/TableColumnVisibilityItemReqDTO");
        assertThat(visibilitySaveSchema.path("properties").path("layoutVersion").path("type").asText())
                .isEqualTo("integer");
        var visibilityItemSchema = root.path("components").path("schemas").path("TableColumnVisibilityItemReqDTO");
        assertThat(visibilityItemSchema.path("properties").path("visible").path("type").asText())
                .isEqualTo("boolean");
        assertThat(visibilityItemSchema.path("required"))
                .extracting(node -> node.asText())
                .containsExactlyInAnyOrder("id", "visible");
        var visibilityResponse = root.path("components").path("schemas").path("TableColumnVisibilityRspDTO");
        assertThat(visibilityResponse.path("properties").path("saved").path("type").asText())
                .isEqualTo("boolean");
        assertThat(visibilityResponse.path("properties").path("visibility").path("type").asText())
                .isEqualTo("array");
    }
}
