# Theme JSON (schema 1)
Themes are pure data. They are size-capped (256 KB), parsed with kotlinx.serialization, and validated before use. Nothing in them is executed.
```json
{"schema":1,"id":"my-theme","name":"My Theme","collection":"MIDNIGHT",
 "palette":{"background":"#000000","surface":"#111111","primary":"#3D5AFE","onPrimary":"#FFFFFF","text":"#EEEEEE","accent":"#8C9EFF"},
 "wallpaper":{"type":"gradient","colors":["#000000","#1A237E"],"angle":135},
 "font":"sans","iconShape":"squircle",
 "grid":{"columns":4,"rows":6,"pages":3},"dock":{"slots":4,"translucent":true},
 "iconMappings":{"com.android.chrome":"ic_globe"},
 "widgets":[{"type":"clock","page":0,"col":0,"row":0,"spanX":4,"spanY":1}]}
```
Collections: BURGUNDY, SILENT NATURE, MONOCHROME, MIDNIGHT, EARTH TONE, SOFT PASTEL.
Fonts: sans serif mono condensed cursive. Shapes: circle squircle square teardrop. Widgets: clock date weather battery calendar music.
Grid 3–6 cols, 4–8 rows, 1–8 pages; dock 3–6 slots. Icon references must be bare drawable names (no paths).
