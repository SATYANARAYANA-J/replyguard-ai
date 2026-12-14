package com.aireply.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.protections")
public class ProtectionProperties {

    private int maxInputChars = 8000;
    private int rateLimitPerMinute = 30;
    private double defaultConfidenceThreshold = 0.72;

    public int getMaxInputChars() {
        return maxInputChars;
    }

    public void setMaxInputChars(int maxInputChars) {
        this.maxInputChars = maxInputChars;
    }

    public int getRateLimitPerMinute() {
        return rateLimitPerMinute;
    }

    public void setRateLimitPerMinute(int rateLimitPerMinute) {
        this.rateLimitPerMinute = rateLimitPerMinute;
    }

    public double getDefaultConfidenceThreshold() {
        return defaultConfidenceThreshold;
    }

    public void setDefaultConfidenceThreshold(double defaultConfidenceThreshold) {
        this.defaultConfidenceThreshold = defaultConfidenceThreshold;
    }
}
