# F7 playback: quiz sample retains its end across study mode

Devin flagged the issue at PR #78 head `64ff181`: toggling study mode cleared the quiz sample, so the lesson continued past the saved subtitle. On a disposable AOSP API 36 AVD the new UI regression toggled study on and off at 3,277 ms while playing the saved [3,000, 6,000) ms cue. The baseline reached media EOF at 9,007 ms instead of stopping at the cue.

The fix keeps the quiz cue when toggling the study display. The normal transition for non-quiz playback remains, as do explicit continuous play and outside-cue seeks. Modified local test toggled at 3,300 ms and paused at 6,037 ms (READY, playWhenReady=false). Back returned to the original question and answer; the test then corrected the answer without changing the schedule or creating a review event. Existing no-toggle control also passed. On the rollback copy, the same test stopped at 9,005 ms (EOF) and the original source hash was restored.

An isolated HTTPS lab also exercises HTTP 410, toggling study display while the expired item is visible, and then refreshing its link once. The old URL got one request, the two link resolutions went to the specified fixture IDs, and playback after the refresh paused at 6,026 ms. Neither run used YouTube or the Pad.
