package io.github.youndie.pisar.mcp

/**
 * The read-only tools of the first version (the brief's candidates; RQ6 confirms or changes them).
 * The server itself — kore-mcp on loopback with a bearer token and an Origin refusal — is B-23's and
 * B-24's (research §1.3).
 */
public enum class McpTool(
    public val wireName: String,
) {
    ListMeetings("list_meetings"),
    GetMeeting("get_meeting"),
    GetTranscript("get_transcript"),
    SearchTranscripts("search_transcripts"),
    ListSpeakers("list_speakers"),

    /** A meeting while it is being recorded, from a cursor (B-79). */
    GetLiveTranscript("get_live_transcript"),

    /** The same, holding the request until a line comes, for a bounded number of seconds (B-81). */
    WaitForLines("wait_for_lines"),
}
