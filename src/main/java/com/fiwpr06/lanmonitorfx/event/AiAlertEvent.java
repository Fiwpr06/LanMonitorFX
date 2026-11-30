package com.fiwpr06.lanmonitorfx.event;

import com.fiwpr06.lanmonitorfx.ai.AiEvidence;
import com.fiwpr06.lanmonitorfx.model.ClientSession;

/**
 * Sự kiện thông báo khi AI phát hiện và lưu bằng chứng hành vi bất thường trên một máy sinh viên.
 */
public class AiAlertEvent extends AppEvent {

    private final ClientSession session;
    private final AiEvidence evidence;

    public AiAlertEvent(ClientSession session, AiEvidence evidence) {
        this.session = session;
        this.evidence = evidence;
    }

    public ClientSession getSession() {
        return session;
    }

    public AiEvidence getEvidence() {
        return evidence;
    }
}
