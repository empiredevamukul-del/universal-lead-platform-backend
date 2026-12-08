package com.universalleads.modules.leads.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class LeadControllerTest {

    @Mock
    private LeadService leadService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new LeadController(leadService))
                .setValidator(validator)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listBindsServerSideQueryParameters() throws Exception {
        when(leadService.list(any(LeadQuery.class))).thenReturn(new PagedResponse<>(List.of(), 2, 10, 0, 0));

        mockMvc.perform(get("/api/v1/leads")
                        .param("page", "2")
                        .param("size", "10")
                        .param("search", "  Ravi  ")
                        .param("unassigned", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(10));

        ArgumentCaptor<LeadQuery> query = ArgumentCaptor.forClass(LeadQuery.class);
        verify(leadService).list(query.capture());
        assertThat(query.getValue().page()).isEqualTo(2);
        assertThat(query.getValue().size()).isEqualTo(10);
        assertThat(query.getValue().search()).isEqualTo("  Ravi  ");
        assertThat(query.getValue().includeUnassignedOwner()).isTrue();
        assertThat(query.getValue().tab()).isEqualTo("unassigned");
    }

    @Test
    void createRejectsMissingPipelineAndStage() throws Exception {
        mockMvc.perform(post("/api/v1/leads")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ravi Sharma\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.fieldErrors", org.hamcrest.Matchers.hasSize(2)));
    }
}
