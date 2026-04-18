package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.Policy;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

@ApplicationScoped
public class PolicyLifecycleLogger {

    private static final Logger LOG = Logger.getLogger(PolicyLifecycleLogger.class);

    public void loaded(Policy policy) {
        LOG.infov("Policy loaded policyId={0} version={1} hash={2}",
                policy.id(), policy.version(), policy.configHash());
    }

    public void reloaded(Policy oldPolicy, Policy newPolicy) {
        LOG.infov("Policy reloaded policyId={0} oldVersion={1} newVersion={2} oldHash={3} newHash={4}",
                newPolicy.id(),
                oldPolicy.version(),
                newPolicy.version(),
                oldPolicy.configHash(),
                newPolicy.configHash());
    }

    public void rejected(String policyId, String reason) {
        LOG.warnv("Policy rejected policyId={0} reason={1}", policyId, reason);
    }
}
