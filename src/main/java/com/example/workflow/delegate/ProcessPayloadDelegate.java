package com.example.workflow.delegate;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;
import org.cibseven.bpm.engine.delegate.DelegateExecution;
import org.cibseven.bpm.engine.delegate.JavaDelegate;
import org.jboss.logging.Logger;

@Named("processPayloadDelegate")
@ApplicationScoped
public class ProcessPayloadDelegate implements JavaDelegate {

    private static final Logger LOG = Logger.getLogger(ProcessPayloadDelegate.class);

    @Override
    public void execute(DelegateExecution execution) {
        String requestReference = (String) execution.getVariable("requestReference");
        String businessKey = (String) execution.getVariable("businessKey");

        LOG.infov(
                "Processing demo workflow step for processInstance={0}, businessKey={1}, requestReference={2}",
                execution.getProcessInstanceId(),
                businessKey,
                requestReference
        );

        execution.setVariable("delegateProcessed", true);
    }
}
