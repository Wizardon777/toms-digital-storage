# Changelog

All notable changes to **Tom's Digital Storage** are documented in this file.

## - 2026-12-21
### Added
- **Mekanism Chemical Storage & Transfer:** Added **1k–1024k & Creative Chemical Storage Disks**, **Chemical Storage Housing**, **Chemical Inventory Hopper** (with 3×3 ghost chemical filter grid, Whitelist/Blacklist toggle, Overclock upgrades, and JEI ghost drag-and-drop), **Chemical Inventory Connector**, **Chemical Inventory Cable Connector**, **Chemical Sign Link**, and the **Chemicals** Storage Terminal overlay.
- **Replication Integration (`Replication Bridge`):** Added the **Replication Bridge** block (crafted with Replica Ingots, Matter Network Pipes, a Processor, and Redstone) that snaps onto Replication Matter Network Pipes, displays Replication's animated green matter core inside a 3D recessed oak frame, queues item replication directly from linked Storage Terminals, automatically imports finished items from Replicators, and displays network status in **Jade**.
- **Construction Sticks Integration:** Construction Sticks now pull building blocks in strict priority order: **Player Inventory → Portable Disk Drive (inventory or Curios back slot) → Bound Advanced Wireless Terminal Network**.
- **JEI Ingredient Info Pages:** Added JEI documentation tabs for the **Replication Bridge**, **Portable Terminal**, and **Advanced Wireless Terminal**.

## - 2026-12-04
### Added
- **Stock Keeper:** Replaced the Autocrafter with a dedicated network stock maintainer supporting up to 9 item or fluid ghost slots, configurable target stock counts, batch sizes, per-slot enable/disable toggles, JEI ghost drag-and-drop, and Jade HUD tooltips.
- **Live Stock Diagnostics:** Displays real-time status badges (`Stock Reached`, `Processing`, `Missing Items`, `Offline`) and detailed missing-ingredient breakdowns right in the configuration popup.

### Changed
- **Unified Modal Styling:** Updated the Stock Keeper configuration popup to match the mod's beveled light-grey GUI aesthetic.

## - 2026-12-02
### Added
- **Fluid Crafting & Monitoring:** Added support for fluid outputs in Punch Cards, Processors, and the Crafting Monitor (including active fluid job display and cancellation).
- **Fluid Inventory Hopper Upgrades:** Added 3×3 ghost fluid filter grid, Whitelist/Blacklist toggle, Clear button, Overclock Upgrade slots, and JEI ghost drag-and-drop.
