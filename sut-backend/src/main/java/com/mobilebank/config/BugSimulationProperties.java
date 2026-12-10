package com.mobilebank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mobilebank.qa")
public class BugSimulationProperties {
    private boolean seededBugs = false;
    private String logFile = "logs/mobilebank-api.log";

    public boolean isSeededBugs() {
        return seededBugs;
    }

    public void setSeededBugs(boolean seededBugs) {
        this.seededBugs = seededBugs;
    }

    public String getLogFile() {
        return logFile;
    }

    public void setLogFile(String logFile) {
        this.logFile = logFile;
    }
}
