package com.promptproof.backend.run;

import com.promptproof.backend.common.ApiExceptions;
import com.promptproof.backend.run.RunDtos.RunResponse;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RunController.class)
class RunControllerTest {

    private static final String RUNS = "/api/v1/runs";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RunService runService;

    @Test
    void startRun_returns202WithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        UUID suiteId = UUID.randomUUID();
        when(runService.startRun(any())).thenReturn(new RunResponse(id, suiteId, "HR Policy Regression", 16, null,
                "http://localhost:8081", RunStatus.QUEUED, 15, 0, 0, 0, 0, null, null, Instant.now(), null, null, null));

        mockMvc.perform(post(RUNS).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"suiteId\":\"" + suiteId + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", endsWith(RUNS + "/" + id)))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.datasetVersion").value(16));
    }

    @Test
    void startRun_missingSuiteId_returns400() throws Exception {
        mockMvc.perform(post(RUNS).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.suiteId").value("suiteId is required"));

        verifyNoInteractions(runService);
    }

    @Test
    void getRun_unknownId_returns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(runService.getRun(id)).thenThrow(new ApiExceptions.NotFound("Run", id));

        mockMvc.perform(get(RUNS + "/" + id))
                .andExpect(status().isNotFound());
    }
}