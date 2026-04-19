package io.sentinel.sre.application.policy;

import io.quarkus.runtime.StartupEvent;
import io.sentinel.sre.infrastructure.config.PolicyFileWatcher;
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
    private final PolicyFileWatcher policyFileWatcher;
    private final String policyDirectory;

    @Inject
    public PolicyStartupLoader(PolicyLoader policyLoader,
                               PolicyFileWatcher policyFileWatcher,
                               @ConfigProperty(name = "sentinel.policies.directory", defaultValue = "config/policies") String policyDirectory) {
        this.policyLoader = policyLoader;
        this.policyFileWatcher = policyFileWatcher;
        this.policyDirectory = policyDirectory;
    }

    void onStart(@Observes StartupEvent event) {
        Path directory = Path.of(policyDirectory);
        LOG.infov("Loading policies at startup from directory {0}", policyDirectory);
        policyLoader.loadAndActivate(directory);

        LOG.infov("Starting policy file watcher on {0}", policyDirectory);
        policyFileWatcher.start(directory, reloadEvent -> {
            LOG.infov("Policy file changed: {0} — reloading all policies", reloadEvent.changedPath());
            try {
                policyLoader.loadAndActivate(directory);
            } catch (Exception ex) {
                LOG.errorv("Failed to reload policies after file change: {0}", ex.getMessage());
            }
        });
    }
}
