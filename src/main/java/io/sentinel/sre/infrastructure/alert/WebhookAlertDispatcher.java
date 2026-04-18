package io.sentinel.sre.infrastructure.alert;

import io.sentinel.sre.application.alert.AlertDispatcher;
import io.sentinel.sre.application.alert.AlertPayload;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

@ApplicationScoped
public class WebhookAlertDispatcher implements AlertDispatcher {

    private static final Logger LOG = Logger.getLogger(WebhookAlertDispatcher.class);

    @Override
    public String channelId() {
        return "webhook-default";
    }

    @Override
    public void dispatch(AlertPayload payload) {
        LOG.infov("Webhook alert dispatched policy={0} service={1} sli={2} severity={3} dedupKey={4}",
                payload.policyId(),
                payload.serviceName(),
                payload.sliId(),
                payload.severity(),
                payload.dedupKey());
    }
}
