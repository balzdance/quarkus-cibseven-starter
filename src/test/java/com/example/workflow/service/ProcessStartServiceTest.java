package com.example.workflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.workflow.api.dto.ProcessStartRequest;
import com.example.workflow.api.dto.ProcessStartResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.security.identity.SecurityIdentity;
import java.security.Principal;
import org.cibseven.bpm.engine.RuntimeService;
import org.cibseven.bpm.engine.runtime.ProcessInstance;
import org.cibseven.bpm.engine.runtime.ProcessInstantiationBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProcessStartServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RuntimeService runtimeService = mock(RuntimeService.class);
    private final ProcessInstantiationBuilder builder = mock(ProcessInstantiationBuilder.class);
    private final ProcessInstance processInstance = mock(ProcessInstance.class);
    private final SecurityIdentity securityIdentity = mock(SecurityIdentity.class);

    private ProcessStartService service;

    @BeforeEach
    void setUp() {
        service = new ProcessStartService();
        service.runtimeService = runtimeService;
        service.objectMapper = objectMapper;
        service.securityIdentity = securityIdentity;

        Principal principal = () -> "portfolio-reviewer";
        when(securityIdentity.getPrincipal()).thenReturn(principal);
        when(runtimeService.createProcessInstanceByKey(ProcessStartService.PROCESS_DEFINITION_KEY)).thenReturn(builder);
        when(builder.businessKey("order-4711")).thenReturn(builder);
        when(builder.setVariables(anyMap())).thenReturn(builder);
        when(builder.execute()).thenReturn(processInstance);
        when(processInstance.getProcessInstanceId()).thenReturn("process-instance-1");
    }

    @Test
    @SuppressWarnings("unchecked")
    void startsProcessWithBusinessKeyRequestReferenceAndVariables() throws Exception {
        ProcessStartRequest request = new ProcessStartRequest(
                "order-4711",
                "req-2026-0001",
                objectMapper.readTree("""
                        {
                          "customerId": "c-123",
                          "amount": 42.5,
                          "currency": "EUR"
                        }
                        """)
        );

        ProcessStartResponse response = service.startProcess(request);

        assertEquals("process-instance-1", response.processInstanceId());
        assertEquals(ProcessStartService.PROCESS_DEFINITION_KEY, response.processDefinitionKey());
        assertEquals("order-4711", response.businessKey());
        assertEquals("req-2026-0001", response.requestReference());
        assertEquals("ACCEPTED", response.status());

        ArgumentCaptor<java.util.Map<String, Object>> variables = ArgumentCaptor.forClass(java.util.Map.class);
        verify(builder).setVariables(variables.capture());

        assertEquals("req-2026-0001", variables.getValue().get("requestReference"));
        assertEquals("order-4711", variables.getValue().get("businessKey"));
        assertEquals("portfolio-reviewer", variables.getValue().get("submittedBy"));
        assertEquals("{\"customerId\":\"c-123\",\"amount\":42.5,\"currency\":\"EUR\"}", variables.getValue().get("payloadJson"));
    }
}
