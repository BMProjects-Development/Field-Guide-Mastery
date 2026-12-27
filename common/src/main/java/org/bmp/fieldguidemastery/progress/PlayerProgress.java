package org.bmp.fieldguidemastery.progress;

import java.util.LinkedHashMap;
import java.util.Map;

public final class PlayerProgress {
    public int schemaVersion = 2;
    public boolean migrateDiscovery;
    public long mobKills;
    public java.util.Set<String> stages = new java.util.HashSet<>();
    public Map<String, EntryProgress> entries = new LinkedHashMap<>();
    public Map<String, String> medalNotes = new LinkedHashMap<>();
}
