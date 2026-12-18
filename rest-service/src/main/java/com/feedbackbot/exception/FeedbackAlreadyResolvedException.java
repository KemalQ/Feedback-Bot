package com.feedbackbot.exception;

public class FeedbackAlreadyResolvedException extends RuntimeException {
    public FeedbackAlreadyResolvedException() {
        super("FEEDBACK_ALREADY_RESOLVED");
    }
}
