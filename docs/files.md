# Machine files

One file is one machine. The name of the file is the name of the machine: only `a-z`, `0-9`, `_`, `-` and `.`. It is saved
with the machines, do not change it.

```java
ingenia.registerHook(new NexoHook());              // only if the files use other plugins
ingenia.registerProcessor("combs", options -> new CombProcessor(options.getInt("ticks", 200)));

MachineLoader loader = ingenia.createLoader().addFolder("machines");
LoadReport report = loader.load();
```

- The folder is read with its subfolders. When it does not exist, it is created with the files that your jar has at the
  same path.
- `load()` again reads the files again, for a reload command. The machines already placed follow and keep their items.
- `report.loaded()` has the machines, `report.failures()` the file and what is wrong. The log has them too.

| A file | Its machines |
|---|---|
| has a mistake the first time | do not exist, the other files are loaded |
| has a mistake when read again | stay as they were |
| is gone | stop, and keep their items until the file is back |

## Without code

```yaml
item:
  block: smithing_table
  name: "<gold>Press"
  lore: "<gray>Made without any code"

menu:
  title: "<gold>Press</gold> %time-left% s"
  layout:
    - "II#A#OOOO"
    - "F########"
  decor: { "#": gray_stained_glass_pane }

fuel: { coal: 1600, charcoal: 1600 }

recipes:
  - input: { item: coal_block, amount: 8 }
    ticks: 400
    results: diamond
  - input: sugar_cane
    ticks: 40
    results:
      - { item: paper, amount: 2 }
      - { item: sugar, chance: 0.25 }
```

## With your code

The shape is in the file, and the work in your plugin:

```yaml
item: nexo:centrifuge

structure:
  layers:                          # from bottom to top, the last row is the front
    - ["CCC", "CCC", "CCC"]
    - ["CCC", "C C", "C@C"]
    - ["CCC", "CCC", "CCC"]
  parts:
    C: [iron_block, nexo:casing]   # one or the other

menu:
  title: "<white>%progress-bar%"
  progress-bar: ["\uE001", "\uE002", "\uE003"]
  layout:
    - "IIIIIIAFB"
    - "OOOOOOOOO"
  slots:
    B: { name: bottle, item: glass_bottle }

fuel: { coal: 1600 }
processor: combs
options: { ticks: 25 }             # given to your code
```

## Fields

| Field | Value |
|---|---|
| `item` | A block, or `block`, `name` and `lore` in MiniMessage. Required |
| `structure` | `layers`, `parts`, `effect` and [`model`](machines.md#one-model-for-the-whole-structure), for a machine of [several blocks](machines.md#a-machine-of-several-blocks) |
| `menu` | `layout` is required. Also `title`, `decor`, `slots`, `progress-bar`, [`arrow`](machines.md#the-arrow) and `refresh`, as in [the menu](machines.md#the-menu) |
| `fuel` | The ticks of each fuel. Without it, the machine works on its own |
| `recipes` | `input`, `ticks` and `results`. An amount for the input, an amount and a `chance` from 0 to 1 for a result |
| `processor` | The name of your code, instead of `recipes`, with its `options` |

With a `processor`, a slot can have only a `name`: your code then chooses
[what goes in](machines.md#a-slot-for-your-own-items).

`name:id` works for the item, the parts, the inputs and the results, with a [hook](machines.md#by-its-name-from-your-configuration).
When the other plugin loads its items after the start of the server, call `load()` when it says so.

An input such as `paper` accepts any paper, renamed or not. When several recipes accept an item, the first one with
enough items is used: write the one for ten before the one for one.

With `amount: 0`, the input is not consumed: the machine gives the results again and again, until its outputs are full.

A field that does not exist is a mistake, so that a typing error is never ignored.
