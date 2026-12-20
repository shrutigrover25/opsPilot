package com.example.opspilot.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "copilot")
public class CopilotProperties {

    private final Ingest ingest = new Ingest();
    private final Grouping grouping = new Grouping();
    private final Analysis analysis = new Analysis();
    private final Alerts alerts = new Alerts();
    private List<ServiceConfig> services = new ArrayList<>();

    public Ingest getIngest() {
        return ingest;
    }

    public Grouping getGrouping() {
        return grouping;
    }

    public Analysis getAnalysis() {
        return analysis;
    }

    public Alerts getAlerts() {
        return alerts;
    }

    public List<ServiceConfig> getServices() {
        return services;
    }

    public void setServices(List<ServiceConfig> services) {
        this.services = services;
    }

    public Optional<ServiceConfig> service(String name) {
        return services.stream().filter(s -> s.getName().equals(name)).findFirst();
    }

    public static class Ingest {
        /** Shared secret that log shippers send in the X-Api-Key header. Empty disables the check. */
        private String apiKey = "";
        /** How many log lines before an error are kept as context for the AI. */
        private int recentLogLines = 30;

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public int getRecentLogLines() {
            return recentLogLines;
        }

        public void setRecentLogLines(int recentLogLines) {
            this.recentLogLines = recentLogLines;
        }
    }

    public static class Grouping {
        /** Number of in-app frames that make up an error's fingerprint. */
        private int fingerprintFrames = 5;

        public int getFingerprintFrames() {
            return fingerprintFrames;
        }

        public void setFingerprintFrames(int fingerprintFrames) {
            this.fingerprintFrames = fingerprintFrames;
        }
    }

    public static class Analysis {
        private boolean enabled = true;
        /** Lines shown above and below the failing line of each frame. */
        private int snippetRadius = 12;
        /** In-app frames whose source is sent to the model. */
        private int framesWithSource = 3;
        /** Extra code chunks pulled from the vector store. */
        private int relatedChunks = 4;
        private double similarityThreshold = 0.3;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getSnippetRadius() {
            return snippetRadius;
        }

        public void setSnippetRadius(int snippetRadius) {
            this.snippetRadius = snippetRadius;
        }

        public int getFramesWithSource() {
            return framesWithSource;
        }

        public void setFramesWithSource(int framesWithSource) {
            this.framesWithSource = framesWithSource;
        }

        public int getRelatedChunks() {
            return relatedChunks;
        }

        public void setRelatedChunks(int relatedChunks) {
            this.relatedChunks = relatedChunks;
        }

        public double getSimilarityThreshold() {
            return similarityThreshold;
        }

        public void setSimilarityThreshold(double similarityThreshold) {
            this.similarityThreshold = similarityThreshold;
        }
    }

    public static class Alerts {
        /** Occurrences inside spike-window that count as a spike. */
        private int spikeThreshold = 20;
        private Duration spikeWindow = Duration.ofMinutes(5);
        /** Minimum gap between two alerts for the same incident. */
        private Duration cooldown = Duration.ofMinutes(30);
        /** Public URL of the dashboard, used for links in alerts. */
        private String dashboardUrl = "http://localhost:8080";
        private String slackWebhookUrl = "";
        private String telegramBotToken = "";
        private String telegramChatId = "";
        private String telegramApiUrl = "https://api.telegram.org";

        public int getSpikeThreshold() {
            return spikeThreshold;
        }

        public void setSpikeThreshold(int spikeThreshold) {
            this.spikeThreshold = spikeThreshold;
        }

        public Duration getSpikeWindow() {
            return spikeWindow;
        }

        public void setSpikeWindow(Duration spikeWindow) {
            this.spikeWindow = spikeWindow;
        }

        public Duration getCooldown() {
            return cooldown;
        }

        public void setCooldown(Duration cooldown) {
            this.cooldown = cooldown;
        }

        public String getDashboardUrl() {
            return dashboardUrl;
        }

        public void setDashboardUrl(String dashboardUrl) {
            this.dashboardUrl = dashboardUrl;
        }

        public String getSlackWebhookUrl() {
            return slackWebhookUrl;
        }

        public void setSlackWebhookUrl(String slackWebhookUrl) {
            this.slackWebhookUrl = slackWebhookUrl;
        }

        public String getTelegramBotToken() {
            return telegramBotToken;
        }

        public void setTelegramBotToken(String telegramBotToken) {
            this.telegramBotToken = telegramBotToken;
        }

        public String getTelegramChatId() {
            return telegramChatId;
        }

        public void setTelegramChatId(String telegramChatId) {
            this.telegramChatId = telegramChatId;
        }

        public String getTelegramApiUrl() {
            return telegramApiUrl;
        }

        public void setTelegramApiUrl(String telegramApiUrl) {
            this.telegramApiUrl = telegramApiUrl;
        }
    }

    public static class ServiceConfig {
        private String name;
        /** Package prefixes that belong to the app, e.g. com.acme.shop. Empty means "not a known library". */
        private List<String> packages = new ArrayList<>();
        /** Local folder with the service's source code. */
        private String sourcePath;
        /** Or a git repository to clone. */
        private String gitUrl;
        private String gitBranch = "main";
        private boolean indexOnStartup = true;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public List<String> getPackages() {
            return packages;
        }

        public void setPackages(List<String> packages) {
            this.packages = packages;
        }

        public String getSourcePath() {
            return sourcePath;
        }

        public void setSourcePath(String sourcePath) {
            this.sourcePath = sourcePath;
        }

        public String getGitUrl() {
            return gitUrl;
        }

        public void setGitUrl(String gitUrl) {
            this.gitUrl = gitUrl;
        }

        public String getGitBranch() {
            return gitBranch;
        }

        public void setGitBranch(String gitBranch) {
            this.gitBranch = gitBranch;
        }

        public boolean isIndexOnStartup() {
            return indexOnStartup;
        }

        public void setIndexOnStartup(boolean indexOnStartup) {
            this.indexOnStartup = indexOnStartup;
        }
    }
}
