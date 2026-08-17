package com.example.appbuilder.compiler;

import com.example.appbuilder.model.ProjectModel;
import com.example.appbuilder.model.ProjectModel.BlockNode;
import com.example.appbuilder.model.ProjectModel.ViewNode;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BlockToSourceConverter {
    public GeneratedProject convert(ProjectModel project) {
        GeneratedProject generated = new GeneratedProject();
        generated.put("src/main/AndroidManifest.xml", manifest(project));
        generated.put("src/main/res/layout/activity_main.xml", layout(project.rootView));
        generated.put("src/main/java/" + project.packageName.replace('.', '/') + "/" + project.activityName + ".java", activity(project));
        return generated;
    }

    private String manifest(ProjectModel p) {
        StringBuilder out = new StringBuilder("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n");
        for (String permission : p.permissions) out.append("  <uses-permission android:name=\"").append(escape(permission)).append("\"/>\n");
        out.append("  <application android:theme=\"@style/AppTheme\" android:label=\"").append(escape(p.appLabel)).append("\">\n")
           .append("    <activity android:name=\".").append(p.activityName).append("\" android:exported=\"true\">\n")
           .append("      <intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter>\n")
           .append("    </activity>\n  </application>\n</manifest>\n");
        return out.toString();
    }

    private String layout(ViewNode node) {
        StringBuilder out = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        emitView(out, node, 0);
        return out.toString();
    }

    private void emitView(StringBuilder out, ViewNode node, int depth) {
        String indent = "  ".repeat(depth);
        out.append(indent).append('<').append(androidClass(node.type));
        out.append("\n").append(indent).append("  android:id=\"@+id/").append(safeId(node.id)).append("\"");
        out.append("\n").append(indent).append("  android:layout_width=\"").append(node.attributes.getOrDefault("layout_width", "match_parent")).append("\"");
        out.append("\n").append(indent).append("  android:layout_height=\"").append(node.attributes.getOrDefault("layout_height", "wrap_content")).append("\"");
        for (Map.Entry<String, String> e : node.attributes.entrySet()) {
            if (e.getKey().startsWith("layout_")) continue;
            out.append("\n").append(indent).append("  android:").append(e.getKey()).append("=\"").append(escape(e.getValue())).append("\"");
        }
        if (node.children.isEmpty()) { out.append(" />\n"); return; }
        out.append(">\n");
        for (ViewNode child : node.children) emitView(out, child, depth + 1);
        out.append(indent).append("</").append(androidClass(node.type)).append(">\n");
    }

    private String activity(ProjectModel p) {
        StringBuilder out = new StringBuilder();
        out.append("package ").append(p.packageName).append(";\n\n")
           .append("import android.app.*;\nimport android.os.*;\nimport android.content.*;\nimport android.view.*;\nimport android.widget.*;\nimport java.util.*;\n\n")
           .append("public class ").append(p.activityName).append(" extends Activity {\n")
           .append("  @Override protected void onCreate(Bundle savedInstanceState) {\n")
           .append("    super.onCreate(savedInstanceState);\n    setContentView(R.layout.activity_main);\n");
        for (String eventName : p.eventBlocks.keySet()) {
            if (eventName.startsWith("onClick:")) out.append("    bind_").append(safeId(eventName.substring(8))).append("();\n");
        }
        emitBlocks(out, p.eventBlocks.get("onCreate"), 2);
        out.append("  }\n");
        for (Map.Entry<String, List<BlockNode>> event : p.eventBlocks.entrySet()) {
            if ("onCreate".equals(event.getKey())) continue;
            if (event.getKey().startsWith("onClick:")) emitClickHandler(out, event.getKey().substring(8), event.getValue());
        }
        out.append("}\n");
        return out.toString();
    }

    private void emitClickHandler(StringBuilder out, String id, List<BlockNode> blocks) {
        out.append("  private void bind_").append(safeId(id)).append("() {\n")
           .append("    findViewById(R.id.").append(safeId(id)).append(").setOnClickListener(v -> {\n");
        emitBlocks(out, blocks, 3);
        out.append("    });\n  }\n");
    }

    private void emitBlocks(StringBuilder out, List<BlockNode> blocks, int depth) {
        if (blocks == null) return;
        for (BlockNode b : blocks) emitBlock(out, b, depth);
    }

    private void emitBlock(StringBuilder out, BlockNode b, int depth) {
        String i = "  ".repeat(depth);
        switch (b.opcode) {
            case "var_set" -> out.append(i).append(b.fields.get("name")).append(" = ").append(expr(b.fields.get("value"))).append(";\n");
            case "text_set" -> out.append(i).append("((TextView)findViewById(R.id.").append(safeId(b.fields.get("viewId"))).append(")).setText(").append(expr(b.fields.get("text"))).append(");\n");
            case "toast" -> out.append(i).append("Toast.makeText(this, ").append(expr(b.fields.get("text"))).append(", Toast.LENGTH_SHORT).show();\n");
            case "if" -> { out.append(i).append("if (").append(expr(b.fields.get("condition"))).append(") {\n"); emitBlocks(out, b.branches.get("then"), depth + 1); out.append(i).append("} else {\n"); emitBlocks(out, b.branches.get("else"), depth + 1); out.append(i).append("}\n"); }
            case "repeat" -> { out.append(i).append("for (int _i = 0; _i < ").append(expr(b.fields.get("count"))).append("; _i++) {\n"); emitBlocks(out, b.children, depth + 1); out.append(i).append("}\n"); }
            case "raw_java" -> out.append(i).append(b.fields.getOrDefault("code", "")).append("\n");
            default -> throw new IllegalArgumentException("Unsupported block opcode: " + b.opcode);
        }
    }

    private String expr(String raw) {
        if (raw == null) return "null";
        if (raw.startsWith("java:")) return raw.substring(5);
        if (raw.equals("true") || raw.equals("false") || raw.matches("-?\\d+(\\.\\d+)?")) return raw;
        return '"' + raw.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private String androidClass(String type) {
        return switch (type) {
            case "ConstraintLayout" -> "androidx.constraintlayout.widget.ConstraintLayout";
            case "RecyclerView" -> "androidx.recyclerview.widget.RecyclerView";
            default -> type;
        };
    }

    private String safeId(String id) {
        return id == null ? "view" : id.replaceAll("[^A-Za-z0-9_]", "_").toLowerCase(Locale.US);
    }

    private String escape(String value) {
        return value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
