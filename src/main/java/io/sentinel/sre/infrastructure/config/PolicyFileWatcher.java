package io.sentinel.sre.infrastructure.config;

import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

@ApplicationScoped
public class PolicyFileWatcher {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public void start(Path directory, Consumer<PolicyReloadEvent> callback) {
        Objects.requireNonNull(directory, "directory must not be null");
        Objects.requireNonNull(callback, "callback must not be null");
        executor.submit(() -> watchLoop(directory, callback));
    }

    void watchLoop(Path directory, Consumer<PolicyReloadEvent> callback) {
        try (WatchService watchService = FileSystems.getDefault().newWatchService()) {
            directory.register(
                    watchService,
                    StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY,
                    StandardWatchEventKinds.ENTRY_DELETE
            );
            while (!Thread.currentThread().isInterrupted()) {
                WatchKey key = watchService.take();
                key.pollEvents().forEach(event -> {
                    Path changed = directory.resolve((Path) event.context());
                    callback.accept(new PolicyReloadEvent(changed, Instant.now()));
                });
                if (!key.reset()) {
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to watch policy directory " + directory, e);
        }
    }
}
