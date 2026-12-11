package com.gugas749.abysscore.features.bulk;

import java.util.ArrayList;
import java.util.List;

// permLevel 0 = everyone, 2 = OP
public class BulkCommandData {
    public String name;
    public int permLevel;
    public List<String> commands;



    public BulkCommandData() {
        this.commands = new ArrayList<>();
    }

    public BulkCommandData(String name, int permLevel, List<String> commands) {
        this.name = name;
        this.permLevel = permLevel;
        this.commands = new ArrayList<>(commands);
    }

    @Override
    public String toString() {
        return "BulkCommand{name='" + name + "', perm=" + permLevel + ", cmds=" + commands + "}";
    }
}
