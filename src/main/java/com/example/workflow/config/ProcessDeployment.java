package com.example.workflow.config;

import com.example.workflow.service.ProcessStartService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.cibseven.bpm.engine.RepositoryService;
import org.cibseven.bpm.quarkus.engine.extension.event.CamundaEngineStartupEvent;
import org.jboss.logging.Logger;

@ApplicationScoped
public class ProcessDeployment {

    private static final Logger LOG = Logger.getLogger(ProcessDeployment.class);
    private static final String DEPLOYMENT_NAME = "demo-processes";
    private static final String DEMO_PROCESS_RESOURCE = "processes/demo-process.bpmn";

    @Inject
    RepositoryService repositoryService;

    void deployProcesses(@Observes CamundaEngineStartupEvent event) {
        repositoryService.createDeployment()
                .name(DEPLOYMENT_NAME)
                .addClasspathResource(DEMO_PROCESS_RESOURCE)
                .enableDuplicateFiltering(true)
                .deploy();

        LOG.infov(
                "Ensured BPMN deployment {0} with process definition key {1}",
                DEPLOYMENT_NAME,
                ProcessStartService.PROCESS_DEFINITION_KEY
        );
    }
}
