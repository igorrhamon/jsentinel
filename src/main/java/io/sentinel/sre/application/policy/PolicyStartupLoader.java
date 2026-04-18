package io.sentinel.sre.application.policy;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.nio.file.Path;

@ApplicationScoped
public class PolicyStartupLoader {

    private static final Logger LOG = Logger.getLogger(PolicyStartupLoader.class);

    private final PolicyLoader policyLoader;
    private final String policyDirectory;

    @Inject
    public PolicyStartupLoader(PolicyLoader policyLoader,
                               @ConfigProperty(name = "sentinel.policies.directory", defaultValue = "config/policies") String policyDirectory) {
        this.policyLoader = policyLoader;
        this.policyDirectory = policyDirectory;
    }

    void onStart(@Observes StartupEvent event) {
        LOG.infov("Loading policies at startup from directory {0}", policyDirectory);
        policyLoader.loadAndActivate(Path.of(policyDirectory));
    }
}
