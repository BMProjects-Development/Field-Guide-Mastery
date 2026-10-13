package org.bmp.fieldguidemastery.progress;

import java.util.LinkedHashMap;
import java.util.Map;

public final class PlayerProgress {
    public int schemaVersion = 1;
    public boolean imported;
    public boolean publicProfile = true;
    public Map<String, EntryProgress> entries = new LinkedHashMap<>();
    public java.util.List<String> equippedMedals = new java.util.ArrayList<>(java.util.Collections.nCopies(BuildRules.SLOTS, ""));
    public Map<String, Integer> claimedRewards = new LinkedHashMap<>();
    public String title = "", prefix = "";
}
