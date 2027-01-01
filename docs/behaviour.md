# Behaviour

## The block

| What happens | Result |
|---|---|
| A player breaks it | The content and the machine drop. In creative, only the content |
| An explosion | The content and the machine drop |
| A piston, an enderman, a wither, fire | Refused |
| It melts, oxidizes or is stripped with an axe | Refused |
| WorldEdit or `/setblock` replaces it | The machine stops at its next visit, at the latest when it is opened or its chunk loads. The content stays, and drops when a block is placed or broken there |
| Its type is not registered | It stops, with one line in the console, 30 seconds after the start at the earliest. The content is kept: it starts again once the type is registered, and drops when it is broken |

### The walls of a structure

| What happens | Result |
|---|---|
| The last block is placed, the machine itself included | The edges of the structure and a sound show that it is complete. Not at a start, when a chunk loads or when the files are read again |
| A wall is broken, blown up, burnt, taken by an enderman | The machine pauses with its content and its progress, and goes on once it is built again |
| Its [model](machines.md#one-model-for-the-whole-structure) | Never saved: it is removed with the structure, the machine, the chunk or the plugin, and nothing stays after a crash. If a command removes it, it comes back at the next visit or click |
| A piston | Refused while the structure is complete |
| WorldEdit or `/setblock` replaces a wall | Seen at the next click, or in 5 seconds if the machine works. When this click finds it complete, it is shown too |
| The chunk of a wall is not loaded | The wall is trusted: nobody can have changed it |
| Two machines share a wall | Both work, and both pause when it is broken. A click or a hopper on it reaches the nearest machine, always the same one when they are as near |

An action cancelled by another plugin is always respected. But a machine is not a chest for a protection plugin: a
region can forbid chests and still allow a click on your block. Use `canOpen` to add your own rule.

## The time

A machine works while its chunk is loaded, and stops with it. The time spent unloaded is not caught up.

## The work

| Case | Result |
|---|---|
| The item is taken or swapped | The work is cancelled, even at the last tick |
| The item of a [slot chosen by your processor](machines.md#a-slot-for-your-own-items) is put, taken or swapped | The works are cancelled too |
| The outputs are full | The results already rolled wait inside. They are never rolled again |
| Your processor fails | This machine stops and keeps its content. One trace in the console, and another try when an item moves |

## The hoppers

They work with every machine, at their usual pace, minecarts included, and redstone stops them.

- **In:** the fuel goes to the fuel, the items of a named slot to their slot, the rest to the inputs that accept it. The
  inputs share: each item goes to the least filled one. An item that fits nowhere stays in the hopper, and does not block
  the others.
- **Out:** a hopper below takes the outputs, and only them.

If `hopper.disable-move-event` is true in the configuration of Paper, the hoppers ignore the machines, with a warning.
Droppers and comparators see an ordinary block.

## The save

Each machine is in its chunk, under the name of your plugin. It is written when something changes, at most once per tick,
and fully when the chunk unloads or the server stops.

After a crash, a machine comes back like a chest: as it was at the last save of the world. The progress of the current
work can go back a little.

When the menu changes, each item finds its slot by its role. The item of a removed slot goes to the outputs.

## Limits

- Paper only, from 1.21.4. No Folia.
- The moving title needs the internal code of the game. On a version that is not supported yet, the title stays still,
  with a warning, and everything else works. The arrow never needs it.
- Two plugins that both use Ingenia do not see the machines of each other: a wall can serve both, and each one answers a click on it.
