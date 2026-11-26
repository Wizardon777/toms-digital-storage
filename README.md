# Tom's Digital Storage

A digital disk storage addon for **Tom's Simple Storage Mod** on **Minecraft 26.1.2 (NeoForge)**.

## Features
- **Tiered Storage Disks:** 1k, 4k, 16k, 64k, and Creative (`∞`) Storage Disks with lossless empty-disk disassembly.
- **8-Bay Disk Drive:** Live 3D bay LEDs (Green / Orange / Red), gauge notches, redstone comparator output, and multi-drive rack priority (`Lowest` → `Highest`).
- **Disk Workbench:** 18-slot ghost item Whitelist/Blacklist partitioning, automatic whitelist precedence, and Void Overflow toggle.
- **Disk Manager:** Automated disk-to-disk item migration with a proportional progress bar.
- **Integrations:** Full support for Tom's Simple Storage, JEI, Jade HUD tooltips, and Survival Advancements.

## Building from Source
1. Place the NeoForge 26.1 JARs for **Tom's Simple Storage** and **Jade** inside the `libs/` directory.
2. Run `./gradlew runData build`.
3. The compiled mod JAR will be output to `build/libs/`.

## .JAR available for download on Curseforge
https://www.curseforge.com/minecraft/mc-mods/toms-digital-storage/preview
