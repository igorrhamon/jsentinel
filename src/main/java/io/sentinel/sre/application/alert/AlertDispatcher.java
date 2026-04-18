package io.sentinel.sre.application.alert;

public interface AlertDispatcher {
    String channelId();

    void dispatch(AlertPayload payload);
}
