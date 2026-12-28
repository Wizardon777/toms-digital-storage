# Tom's Digital Storage

[![Minecraft](https://img.shields.io/badge/Minecraft-26.1.2-4CAF50?style=flat-square&logo=minecraft&logoColor=white)](https://minecraft.net)
[![NeoForge](https://img.shields.io/badge/NeoForge-26.1.2.15-E67E22?style=flat-square)](https://neoforged.net)
[![License](https://img.shields.io/badge/License-MIT-0288D1?style=flat-square)](TEMPLATE_LICENSE.txt)
[![CurseForge](https://img.shields.io/curseforge/dt/1831476?style=flat-square&logo=curseforge&logoColor=white&label=CurseForge&color=F16436)](https://www.curseforge.com/minecraft/mc-mods/toms-digital-storage)
[![Modrinth](https://img.shields.io/modrinth/dt/toms-digital-storage?style=flat-square&logo=modrinth&logoColor=white&label=Modrinth&color=1BD96A)](https://modrinth.com/mod/toms-digital-storage)
[![GitHub Release](https://img.shields.io/github/v/release/Wizardon777/toms-digital-storage?style=flat-square&logo=github&label=Release&color=0288D1)](https://github.com/Wizardon777/toms-digital-storage/releases)

A digital item and fluid storage addon for **Tom's Simple Storage Mod** on **Minecraft 26.1.2 (NeoForge)**.

## Overview

**Tom's Digital Storage** adds high-capacity digital storage disks, multi-drive racks, automated crafting and machine processing, network item and fluid transfer, live stock & network diagnostics, wireless network bridges, and a wearable backpack terminal to your **Tom's Simple Storage** setup.

* **Minecraft:** 26.1.2
* **Mod Loader:** NeoForge
* **Required Dependency:** Tom's Simple Storage Mod (26.1+)

---

## Core Features

### Item & Fluid Storage Disks
* **7 Storage Tiers:** 1k, 4k, 16k, 64k, 256k, 1024k, and Creative (`∞`) for both **Item Storage Disks** and **Fluid Storage Disks**.
* **Clear Capacity Readouts:** Tooltips display stored and total capacity in **Items** for Item Disks and **Buckets (`mB`)** for Fluid Disks.
* **Reclaimable Parts:** Empty disks can be disassembled back into their storage component and housing via crafting or `Shift + Right-Click` in hand.

### 8-Bay Disk Drive
* **Mixed Disk Bays:** Holds up to 8 Item or Fluid Storage Disks in any combination.
* **Visual Fill Indicators, Activity LEDs & Adaptive Gauge:** Front-panel LEDs shift from Green (`< 75%`) to Orange (`>= 75%`) to Red (`100%`) with active read/write LED blinking alongside 3D cartridge models, while the GUI storage gauge dynamically switches between a single bar (Item-only or Fluid-only) and **dual side-by-side Item & Fluid columns** when mixed disks are installed.
* **Rack Priority & Redstone:** Adjacent drives form a shared rack with configurable priority (`Lowest` to `Highest`) and emit a proportional comparator signal (`0–15`).

### Live Network Monitor (`Net`)
* **Terminal Network Dashboard:** Open the **`Net`** overlay directly inside any Tom's Storage Terminal to inspect real-time **Item**, **Fluid**, and **Chemical** disk capacity bars, **Network Energizer** FE power levels, top 5 stored entries, online Disk Drives and disk counts, active Processors and queued batches, Wireless Connectors, and active Beacon levels.
* **Dimension Breakdown:** Displays a scrollable list of all connected network devices grouped by dimension with coordinates and wireless link targets.

### Network Energizer & Processing Hopper
* **Network Energizer & Induction Card:** Store Forge Energy (`FE`) in the **Network Energizer** to wirelessly power connected **Processors** and **Advanced Processors** fitted with an **Induction Card**, with live energy bars in the GUI, **Jade** HUD, and **`Net`** terminal dashboard.
* **Processing Hopper:** Machine automation hopper supporting a **3×3 item & fluid ghost filter grid**, independent **Auto-Pull** and **Auto-Push** toggles, an **Overclock Upgrade** slot, and **Jade** status readouts.

### Item & Fluid Hoppers + Fluid Level Emitter
* **Advanced Inventory Hopper:** Directional item importer/exporter featuring a **3×3 ghost filter grid**, **Whitelist / Blacklist** filtering, a **Clear** button, **JEI ghost ingredient drag-and-drop**, an **Overclock Upgrade** slot (up to 4 upgrades), and an **Auto-Pickup Upgrade** slot that collects dropped items in a **5×5×5** area centered on the hopper.
* **Fluid Inventory Hopper:** Directional fluid importer/exporter featuring a **3×3 ghost fluid filter grid**, **Whitelist / Blacklist** filtering, a one-click **Clear** button, **JEI ghost ingredient drag-and-drop** (supports both fluid stacks and fluid containers), and an **Overclock Upgrade** slot (up to 4 upgrades) to boost transfer throughput.
* **Fluid Level Emitter:** Emits a configurable redstone signal when a target fluid in the network goes **above**, **below**, or **equals** a threshold (in `mB` or `Buckets`), with JEI ghost drag-and-drop and bucket click filtering.
* **Fluid Terminals & Storage Tab:** Access, fill, drain, and deposit fluid buckets directly inside the **Fluids** tab of Tom's Storage Terminals, with live fluid autocrafting support.
* **Tank Connectors:** Connect external tanks and multi-block tank structures to your cable network using the **Fluid Inventory Connector** and **Fluid Inventory Cable Connector**.

### XP Storage Unit & Liquid XP
* **High-Capacity XP Tank:** Stores up to **1,000,000 XP** (**20,000,000 mB** of **Liquid XP**) with direct GUI buttons to deposit or withdraw **1 level**, **10 levels**, or **all levels**, plus a live tank fill level bar.
* **Network & Bucket Support:** Integrates directly with your **Tom's Simple Storage** fluid network, supports **Liquid XP Buckets**, and exposes standard NeoForge fluid handler capabilities.
* **Auto-Pickup Upgrade:** Installing an **Auto-Pickup Upgrade** automatically collects nearby XP orbs in a **5×5×5** area around the unit.

### Stock Keeper, Autocrafting, Advanced Processor & Remote Processors
* **Stock Keeper:** Automatically maintains target stock levels for up to **9 items or fluids** across your network by dispatching crafting and processing jobs to connected **Processors**, featuring `-64 / -10 / -1 / +1 / +10 / +64` quick-adjust buttons for target amounts and batch sizes, an **ON / OFF** toggle, and live status/missing-ingredient diagnostics.
* **Processor & Advanced Processor:** Encode 3×3 assembly or multi-input/multi-output machine processing recipes (up to **81 item inputs**, **81 fluid inputs**, **3 item outputs**, and **3 fluid outputs**) onto **Punch Cards** with the **Handheld Programmer**, toggle **`#Tags: ON`** (or auto-detect tags via JEI `+` transfer) to substitute equivalent tagged items (`#minecraft:planks`, `#c:ingots/*`, etc.), and install up to **8 cards** in a **Processor** or **16 cards** in an **Advanced Processor** with **Overclock** and **Parallel Co-Processor** Upgrade support.
* **Recursive Craft Chaining & Live Crafting Monitor (`Jobs`):** Automatically resolves multi-step sub-crafts in the Terminal Craft Request modal and displays **live progress bars and completion percentages** for every active job in **`Jobs`**.
* **Remote Processor Manager (`Proc`):** Rename Processors, toggle `ON/OFF` or `Wait for Machine Output`, and manage inserted Punch Cards and Upgrades directly from any Storage Terminal.

### Sign Links, Wireless Connector, Chunk Loader & Portable Terminal
* **Item & Fluid Sign Links:** Compact cable- or wall-mounted display panels showing live network stock with quick deposit and withdrawal interactions.
* **Wireless Connector:** Bridges remote networks using a bound Wireless or Advanced Wireless Terminal, with optional **Interdimensional Upgrade** support for unlimited cross-dimensional range.
* **Network Chunk Loader:** Keeps its chunk loaded whenever connected to a **Tom's Simple Storage** network powered by an active **Beacon**, ensuring remote wireless bridges, Stock Keepers, and Processors stay online.
* **Portable Terminal:** Wearable Curios backpack (or handheld item) giving you wireless access to your inserted Storage Disks anywhere, with an optional **Auto-Pickup Upgrade** (also compatible with the **XP Storage Unit** and **Advanced Inventory Hopper**).

### Disk Utilities & Unified UI/UX Overhaul
* **Cohesive Native Terminal Aesthetic:** Every overlay (**Items / Fluids / Chemicals**, **Jobs**, **Proc**, and **Net**), machine GUI, scrollbar, and popup modal follows Tom's Simple Storage's native beveled styling with clean tooltip layering, focused search controls, and unified `-64 / -10 / -1 / +1 / +10 / +64` adjustment buttons.
* **Disk Workbench:** Partition disks with up to 18 Whitelist or Blacklist ghost filters and toggle **Void Overflow** protection.
* **Disk Manager:** Migrate items or fluids between disks—or directly from a disk into your storage network—with an **Overclock Upgrade** slot (`1x` to `16x` speed), a live progress bar, animated front-panel transfer dot (`IDLE`, `ACTIVE` sliding transfer animation, and `ERROR` red indicator), and **"Unable to Transfer"** status alerts for mismatched disk types or full storage.
* **Upgrade Slot Indicators:** Empty upgrade slots across all machines, terminals, and overlays display translucent placeholder icons and descriptive hover tooltips.

---

## Mod Integrations

* **Mekanism:** Full chemical storage support with **7 Chemical Storage Disk tiers** (`1k` to `1024k` & Creative `∞`), **Chemical Inventory Hopper** (with 3×3 ghost chemical filter grid, Whitelist/Blacklist, Overclock upgrades, and JEI ghost drag-and-drop), **Chemical Inventory Connector**, **Chemical Inventory Cable Connector**, **Chemical Sign Link**, and a dedicated **Chemicals** terminal overlay.
* **Replication:** Connect your **Tom's Simple Storage** network to a **Replication Matter Network** via the **Replication Bridge** (snaps directly to Matter Network Pipes), browse and queue replicated items straight from any linked Storage Terminal, inspect available matter & active jobs via **Jade**, and automatically import completed items from connected Replicators.
* **Construction Sticks:** Automatically supplies building blocks to **Construction Sticks** in strict priority order: **1. Player Inventory → 2. Portable Disk Drive (inventory or Curios back slot) → 3. Bound Advanced Wireless Terminal Network**.
* **JEI (Just Enough Items):** Recipe lookup, recipe transfer (`+`), ingredient info pages, and ghost drag-and-drop across the **Advanced Inventory Hopper**, **Fluid Inventory Hopper**, **Chemical Inventory Hopper**, **Stock Keeper**, **Handheld Programmer**, and **Disk Workbench**.
* **Jade:** Detailed HUD overlays for Disk Drives, Advanced/Fluid/Chemical Inventory Hoppers, **Processing Hoppers**, **Network Energizers**, Stock Keepers, Processors, Wireless Connectors, Chunk Loaders, Sign Links, Disk Managers, and the **Replication Bridge**.
* **Curios API:** Back-slot equipping and 3D backpack rendering for the **Portable Terminal**.

---

## Building from Source

1. Place the NeoForge 26.1.2 JARs for **Tom's Simple Storage**, **Jade**, **JEI**, **Curios**, **Mekanism**, **Replication**, and **Construction Sticks** into the `libs/` folder.
2. Run `./gradlew build`.
3. Find the compiled mod JAR in `build/libs/`.
