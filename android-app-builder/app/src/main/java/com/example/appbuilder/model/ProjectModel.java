package com.example.appbuilder.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProjectModel {
    public String packageName = "com.generated.app";
    public String activityName = "MainActivity";
    public String appLabel = "Generated App";
    public final ViewNode rootView = new ViewNode("LinearLayout");
    public final Map<String, List<BlockNode>> eventBlocks = new LinkedHashMap<>();
    public final List<String> permissions = new ArrayList<>();

    public static final class ViewNode {
        public final String type;
        public String id;
        public final Map<String, String> attributes = new LinkedHashMap<>();
        public final List<ViewNode> children = new ArrayList<>();

        public ViewNode(String type) {
            this.type = type;
            this.id = "view" + System.nanoTime();
        }
    }

    public static final class BlockNode {
        public final String opcode;
        public final Map<String, String> fields = new LinkedHashMap<>();
        public final Map<String, List<BlockNode>> branches = new LinkedHashMap<>();
        public final List<BlockNode> children = new ArrayList<>();

        public BlockNode(String opcode) {
            this.opcode = opcode;
        }
    }
}
