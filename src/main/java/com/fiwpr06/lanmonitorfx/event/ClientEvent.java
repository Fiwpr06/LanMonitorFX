package com.fiwpr06.lanmonitorfx.event;

import com.fiwpr06.lanmonitorfx.model.ClientSession;
import com.fiwpr06.lanmonitorfx.model.ClientState;

/**
 * Sự kiện thông báo thay đổi trạng thái của một máy trạm sinh viên (Observer Pattern).
 */
public class ClientEvent extends AppEvent {

    public enum EventType {
        CONNECTED,
        DISCONNECTED,
        SCREEN_FRAME_RECEIVED,
        STATE_CHANGED,
        WARNING_TRIGGERED
    }

    private final EventType eventType;
    private final ClientSession session;
    private final ClientState previousState;
    private final ClientState newState;

    public ClientEvent(EventType eventType, ClientSession session) {
        this(eventType, session, session != null ? session.getClientState() : null, session != null ? session.getClientState() : null);
    }

    public ClientEvent(EventType eventType, ClientSession session, ClientState previousState, ClientState newState) {
        this.eventType = eventType;
        this.session = session;
        this.previousState = previousState;
        this.newState = newState;
    }

    public EventType getEventType() {
        return eventType;
    }

    public ClientSession getSession() {
        return session;
    }

    public ClientState getPreviousState() {
        return previousState;
    }

    public ClientState getNewState() {
        return newState;
    }
}
