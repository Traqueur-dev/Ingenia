# Changelog

## 1.2.0

- A structure shows that it is complete: particles along its edges and a sound, when its last block is placed. Turn it
  off with `effect: false` in the files or `.effect(false)`.
- A complete structure can look like a single block: one model of your resource pack covers it, with `model` in the files or
  `.model(...)`.

## 1.1.0

- The progress arrow can have its own item, item model or custom model data, with `arrow` in the files or `.arrow(...)`,
  `.arrowModel(...)` and `.arrowModelData(...)`.

## 1.0.0

- Machines in YAML files, with `createLoader()` and `registerProcessor(...)`.
- Machines of several blocks, with `.structure(...)`.
- Machines on the blocks of other plugins, with a `Hook`, and `.item("lodestone")` by name.
- A named slot can hold your own items, with `.slot('P', "parent")`, `Processor.accepts(slot, item)` and `Machine.item(slot)`.
- Hoppers fill the machines and take their results.
- A work can leave its input in the machine, with `new Job(0, ...)` or `amount: 0`.
- A machine can have no input. `Ingenia.at(block)` and `Machine.takeOutput(amount)` let it empty other machines.
- Fixed: a click on a machine made of a Nexo block opened it and also placed the Nexo block in hand.

## 0.1.0

First version: machines of one block, with a menu, several inputs, time or fuel, a title that follows the progress, and a
save in the chunk.
