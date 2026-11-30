package com.promptproof.backend.suite;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.suite.SuiteDtos.SuiteResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SuiteController.class)
class SuiteControllerTest {

    private static final String SUITES = "/api/v1/suites";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SuiteService suiteService;

    private static final String VALID_CASE = """
            {"caseKey":"TC-001","question":"How many annual leave days do I get?",
             "expectedFacts":["24 days"],"expectedOutcome":"ANSWERED","category":"FACTUAL"}
            """;

    @Test
    void createSuite_returns201WithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        when(suiteService.createSuite(any())).thenReturn(new SuiteResponse(
                id, "HR Policy Regression", null, 1, 0, Instant.now(), Instant.now()));

        mockMvc.perform(post(SUITES).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"HR Policy Regression\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(SUITES + "/" + id)))
                .andExpect(jsonPath("$.datasetVersion").value(1));
    }

    @Test
    void createSuite_blankName_returns400() throws Exception {
        mockMvc.perform(post(SUITES).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("name must not be blank"));

        verifyNoInteractions(suiteService);
    }

    @Test
    void createSuite_duplicateName_returns409() throws Exception {
        when(suiteService.createSuite(any())).thenThrow(new ApiExceptions.Conflict("A suite named 'X' already exists"));

        mockMvc.perform(post(SUITES).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"));
    }

    @Test
    void getSuite_unknownId_returns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(suiteService.getSuite(id)).thenThrow(new ApiExceptions.NotFound("Suite", id));

        mockMvc.perform(get(SUITES + "/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void addCase_badCaseKey_returns400() throws Exception {
        mockMvc.perform(post(SUITES + "/" + UUID.randomUUID() + "/cases").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CASE.replace("TC-001", "tc1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.caseKey").value("caseKey must look like TC-001"));

        verifyNoInteractions(suiteService);
    }

    @Test
    void addCase_businessRuleViolation_returns422() throws Exception {
        UUID suiteId = UUID.randomUUID();
        when(suiteService.addCase(eq(suiteId), any()))
                .thenThrow(new ApiExceptions.BusinessRule("needs at least one expected fact"));

        mockMvc.perform(post(SUITES + "/" + suiteId + "/cases").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CASE))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Business rule violated"));
    }
}