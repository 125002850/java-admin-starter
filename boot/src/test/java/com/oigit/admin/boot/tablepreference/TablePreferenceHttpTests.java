package com.oigit.admin.boot.tablepreference;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class TablePreferenceHttpTests {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;

    private String token;

    @Test
    void readsAndClearsLayoutUnderTheAuthenticatedIdentity() throws Exception {
        String base = "/api/system/table-column-visibility/";
        String table = """
                {"tableId":"http-test"}
                """;
        mvc.perform(request(base + "save").content("""
                        {"tableId":"http-test","visibility":[{"id":"name","visible":false}],"layoutVersion":3}
                        """))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.version").value(0));
        mvc.perform(request(base + "get").content(table))
                .andExpect(jsonPath("$.data.layoutVersion").value(3))
                .andExpect(jsonPath("$.data.visibility[0].visible").value(false));
        mvc.perform(request(base + "clear").content(table)).andExpect(jsonPath("$.code").value(200));
        mvc.perform(request(base + "get").content(table))
                .andExpect(jsonPath("$.data.saved").value(false))
                .andExpect(jsonPath("$.data.visibility").isEmpty());
    }

    @Test
    void rejectsNullAndIncompleteNestedItems() throws Exception {
        for (String item : java.util.List.of("null", "{}", "{\"id\":\"name\"}")) {
            mvc.perform(request("/api/system/table-column-visibility/save").content("""
                            {"tableId":"http-test","visibility":[%s],"layoutVersion":1}
                            """.formatted(item)))
                    .andExpect(jsonPath("$.code").value(400));
        }
    }

    private MockHttpServletRequestBuilder request(String path) throws Exception {
        if (token == null) {
            token = com.oigit.admin.boot.iam.IamTestAuth.adminAccessToken(mvc, mapper);
        }
        return post(path).header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }
}
