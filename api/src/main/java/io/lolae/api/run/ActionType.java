package io.lolae.api.run;

/** Kinds of ledger entry: pipeline-step markers and the external side effects agents perform. */
public enum ActionType {
    AGENT_STEP,
    JIRA_CREATE,
    JIRA_UPDATE,
    SLACK_POST,
    PROFILE_WRITE
}
