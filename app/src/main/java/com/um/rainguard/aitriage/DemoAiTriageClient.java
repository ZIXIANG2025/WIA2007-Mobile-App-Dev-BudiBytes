package com.um.rainguard.aitriage;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Local rule-based AI triage client for demo mode.
 *
 * <p>Generates realistic, structured triage suggestions using ONLY non-personal report fields
 * (category, description, zone, locationName, photoUri). Never reads, logs, or stores any reporter
 * identity or contact details.
 */
public final class DemoAiTriageClient implements AiTriageClient {

    public static final String MODEL_NAME = "demo-rule-based-v1";

    private static boolean forceOffline = false;

    @Nullable
    private final Context context;

    public DemoAiTriageClient() {
        this(null);
    }

    public DemoAiTriageClient(@Nullable Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
    }

    public static void setForceOffline(boolean offline) {
        forceOffline = offline;
    }

    public static boolean isForceOffline() {
        return forceOffline;
    }

    @Override
    public AiTriageResult analyze(TriageInput input) throws Exception {
        if (input == null) {
            throw new IllegalArgumentException("Input required.");
        }

        // 1. Offline & connectivity check
        if (forceOffline || (context != null && !isNetworkAvailable(context))) {
            throw new AiTriageUnavailableException("Device is offline; network connectivity required for AI triage.");
        }

        // 2. Rule-based Category matching (using non-personal fields input.category and input.description)
        ReportCategory category = determineCategory(input.category, input.description);

        // 3. Rule-based Severity heuristic (using input.description, falling back to input.severity)
        Severity severity = determineSeverity(input.description, input.severity);

        // 4. Confidence calculation (reasonable demo value: 0.72f without photo, 0.82f with photo)
        boolean hasPhoto = input.photoUri != null && !input.photoUri.trim().isEmpty();
        float confidence = hasPhoto ? 0.82f : 0.72f;

        // 5. Summary generation (matching RG-5EEA / DemoData style)
        String summary = generateSummary(input, category, hasPhoto);

        // 6. Next Action suggestion
        String nextAction = generateSuggestedAction(category, input.locationName);

        // 7. Safety Advice generation
        String safetyAdvice = generateSafetyAdvice(category, severity);

        return new AiTriageResult(
                category,
                severity,
                confidence,
                summary,
                nextAction,
                safetyAdvice,
                MODEL_NAME
        );
    }

    private boolean isNetworkAvailable(@NonNull Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                NetworkCapabilities capabilities = cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (capabilities != null) {
                    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                }
            }
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnectedOrConnecting();
        } catch (Exception e) {
            return true; // Fallback to online if system service fails
        }
    }

    /**
     * The first match wins, so the most specific hazards come first. General words such as "drain"
     * and "block" come last, because people also use them to describe trees, roads and mud.
     */
    private ReportCategory determineCategory(@Nullable ReportCategory inputCat, @Nullable String desc) {
        if (desc != null && !desc.trim().isEmpty()) {
            String lower = words(desc);
            boolean flooded = containsAny(lower, "overflow", "overtop", "spill", "burst", "flood", "gush");
            if (containsAny(lower, "tree", "branch", "trunk")) {
                return ReportCategory.FALLEN_TREE;
            }
            if (containsAny(lower, "road", "highway", "lane", "tarmac")) {
                boolean blocked = containsAny(lower, "block", "barrier", "closed", "obstruct");
                return blocked && !flooded ? ReportCategory.BLOCKED_ROAD : ReportCategory.FLOODED_ROAD;
            }
            if (containsAny(lower, "sediment", "mud", "sand", "silt", "dirt", "sludge")) {
                return ReportCategory.SEDIMENT;
            }
            if (containsAny(lower, "stagnant", "puddle", "standing water", "pool", "pond")) {
                return ReportCategory.STAGNANT_WATER;
            }
            if (containsAny(lower, "clog", "choke", "leaf", "leaves", "trash", "litter", "debris")) {
                return ReportCategory.CLOGGED_DRAIN;
            }
            if (flooded) {
                return ReportCategory.OVERFLOW;
            }
            if (containsAny(lower, "drain", "culvert", "block")) {
                return ReportCategory.CLOGGED_DRAIN;
            }
        }
        return inputCat != null ? inputCat : ReportCategory.CLOGGED_DRAIN;
    }

    private static String words(String text) {
        return " " + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim() + " ";
    }

    /** Looks at the start of each word: "street" is not a tree and "overflow" is not low. */
    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(" " + word)) return true;
        }
        return false;
    }

    private static final Pattern COMPLETE_BLOCKAGE = Pattern.compile(
            "\\b(?:completely|fully|totally) (?:block(?:s|ed|ing)?|obstruct(?:s|ed|ing)?)\\b"
            + "|\\b(?:block(?:s|ed|ing)?|obstruct(?:s|ed|ing)?) (?:the )?entire "
            + "(?:entrance|exit|road|walkway|path|access route)\\b");

    private Severity determineSeverity(@Nullable String desc, @Nullable Severity inputSeverity) {
        if (desc != null && !desc.trim().isEmpty()) {
            String lower = words(desc);
            java.util.regex.Matcher blockage = COMPLETE_BLOCKAGE.matcher(lower);
            while (blockage.find()) {
                String prefix = lower.substring(0, blockage.start());
                if (!prefix.matches(".*\\b(?:not|never|no longer|isn t|doesn t|didn t)(?: yet| be)? ")) {
                    return Severity.HIGH;
                }
            }
            if (containsAny(lower, "danger", "urgent", "severe", "deep", "impassable", "flood", "hazard",
                    "risk", "heavy rain", "collapsed", "emergency", "high ")) {
                return Severity.HIGH;
            }
            if (containsAny(lower, "moderate", "rising", "clogged", "restricted", "slow", "accumulating",
                    "medium")) {
                return Severity.MEDIUM;
            }
            if (containsAny(lower, "minor", "small", "low ", "slight", "shallow")) {
                return Severity.LOW;
            }
        }
        return inputSeverity != null ? inputSeverity : Severity.MEDIUM;
    }

    private String generateSummary(TriageInput input, ReportCategory category, boolean hasPhoto) {
        String catLabel = UIUtils.categoryLabel(category);
        StringBuilder sb = new StringBuilder();
        sb.append(catLabel).append(" reported at ").append(input.locationName);
        if (input.zone != null && !input.zone.trim().isEmpty()) {
            sb.append(" (").append(input.zone).append(")");
        }
        sb.append(". ");

        String cleanDesc = input.description != null ? input.description.trim() : "";
        if (!cleanDesc.isEmpty()) {
            sb.append(cleanDesc);
            if (!cleanDesc.endsWith(".")) {
                sb.append(".");
            }
            sb.append(" ");
        }

        if (hasPhoto) {
            sb.append("Photo evidence attached. ");
        }

        sb.append("The affected area may disrupt movement or present a campus drainage hazard; on-site inspection recommended. ")
          .append("This is a rule-based demo summary; administrator review is required.");

        return sb.toString();
    }

    private String generateSuggestedAction(ReportCategory category, String locationName) {
        ReportCategory cat = category != null ? category : ReportCategory.CLOGGED_DRAIN;
        switch (cat) {
            case CLOGGED_DRAIN:
                return "Inspect drainage channel at " + locationName + ", clear blockages, and verify water flow.";
            case STAGNANT_WATER:
                return "Inspect standing water at " + locationName + ", check culvert discharge, and dispatch maintenance team if water persists.";
            case OVERFLOW:
                return "Immediately dispatch emergency maintenance team to inspect overflowing drainage at " + locationName + ".";
            case SEDIMENT:
                return "Schedule desilting and sediment removal for drainage channel at " + locationName + ".";
            case FLOODED_ROAD:
                return "Inspect flooded road segment at " + locationName + ", deploy warning signs, and divert traffic if necessary.";
            case FALLEN_TREE:
                return "Dispatch groundskeeping team to remove fallen tree/branches at " + locationName + " and clear pathway.";
            case BLOCKED_ROAD:
                return "Inspect the blocked road at " + locationName + ", set up a detour, and remove the obstruction.";
            default:
                return "Inspect location at " + locationName + ", confirm hazard details, and assign appropriate maintenance team.";
        }
    }

    private String generateSafetyAdvice(ReportCategory category, Severity severity) {
        ReportCategory cat = category != null ? category : ReportCategory.CLOGGED_DRAIN;
        switch (cat) {
            case OVERFLOW:
            case FLOODED_ROAD:
                return "Avoid walking or driving through flooded areas and maintain safe distance from overflowing drains during heavy rain.";
            case STAGNANT_WATER:
                return "Watch for slippery walkway surfaces near standing water and use alternative paved routes where possible.";
            case FALLEN_TREE:
                return "Stay clear of unstable branches and fallen trees; use designated detour paths.";
            case BLOCKED_ROAD:
                return "Use another route and keep clear of the blocked road until it is reopened.";
            case SEDIMENT:
                return "Exercise caution on muddy or slippery pathways near the affected drainage area.";
            case CLOGGED_DRAIN:
            default:
                if (severity == Severity.HIGH) {
                    return "Avoid flooded or blocked pathways and report any worsening conditions immediately to campus security.";
                }
                return "Stay clear of active drainage hazards and report any sudden condition changes.";
        }
    }
}
