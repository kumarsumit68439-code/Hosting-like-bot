# Sketchware-Pro-style On-device Android App Builder Blueprint

This directory is an Android Studio project scaffold for a mobile IDE that mirrors the major Sketchware Pro product areas: a top build toolbar, WYSIWYG view editor, event editor, component manager, block editor, source generator, and on-device APK build pipeline.

## Project structure

- `settings.gradle` and root `build.gradle`: Android Studio project and plugin repositories.
- `app/build.gradle`: Android application module dependencies for AppCompat, ConstraintLayout, RecyclerView, Material Components, Firebase, AAPT2, R8/D8, ECJ, and APK signing.
- `app/src/main/java/com/example/appbuilder/model`: serializable project AST model for views, events, components, and blocks.
- `app/src/main/java/com/example/appbuilder/compiler/BlockToSourceConverter.java`: converts the visual AST into Java source, XML layout, and manifest files.
- `app/src/main/java/com/example/appbuilder/compiler/OnDeviceBuildPipeline.java`: executes AAPT2, ECJ, D8, package merge, and APK signing.

## UI engine contract

The UI layer should persist every canvas/component/block edit into `ProjectModel`:

1. Top toolbar commands call undo/redo transactions, source preview via `BlockToSourceConverter`, and build via `OnDeviceBuildPipeline`.
2. View tab drag/drop creates `ViewNode` instances for layouts and widgets including LinearLayout, RelativeLayout, FrameLayout, ConstraintLayout, ScrollView, RecyclerView, ListView, GridView, TextView, EditText, Button, ImageView, CheckBox, Switch, Spinner, WebView, ProgressBar, SeekBar, VideoView, and custom views.
3. Event tab maps activity/view/component events to `eventBlocks` keys such as `onCreate` and `onClick:button1`.
4. Component tab stores non-visual components as model metadata and exposes component opcodes to the block editor.
5. Property editor writes Android XML attributes into `ViewNode.attributes`, including id, size, margins, padding, background, colors, fonts, and custom attributes.

## Compiler pipeline contract

A production mobile build bundles executable ARM-compatible tool artifacts in app-private storage and invokes them in this order:

1. `aapt2 compile --dir src/main/res -o build/compiled-res`
2. `aapt2 link -I android.jar --manifest src/main/AndroidManifest.xml --java build/generated-sources -o unsigned.apk build/compiled-res/*.flat`
3. `ECJ` compiles generated and user Java files to `.class` files.
4. `D8` converts `.class` files and dependency bytecode to `classes.dex`.
5. ZipFlinger/ApkCreator merges dex, assets, native libraries, resources, and manifests into the unsigned APK.
6. `apksig` signs the APK with v1, v2, and v3 signature schemes.

## Extensibility

- Add new blocks by registering an opcode in the visual palette and adding a case in `BlockToSourceConverter.emitBlock`.
- Add Firebase, AdMob, network, JSON, storage, media, and custom command blocks as code-generation templates.
- Add custom block JSON import/export by mapping imported block definitions to opcode templates and branch/field schemas.
