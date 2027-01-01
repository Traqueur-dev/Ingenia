# Machines

## The block

`.item(...)` is the item to place, and its material is the block. Give the players the one of `type.item()`: Ingenia marks it, so an
ordinary block of the same material stays an ordinary block. Commands and recipes are up to your plugin.

Refused, with a message: blocks with their own content (chest, furnace, sign...), blocks that fall, leaves, doors and
beds, and blocks without a full support such as torches.

The name given to `ingenia.machine("incubator")` is saved with the machines. Do not change it.

### By its name, from your configuration

`.item("lodestone")` works too, and `.item("nexo:centrifuge")` once you have registered a hook. Ingenia knows no other
plugin: your plugin answers its questions.

```java
public final class NexoHook implements Hook {

    @Override
    public String name() {
        return "nexo";
    }

    @Override
    public @Nullable ItemStack item(String id) {
        ItemBuilder builder = NexoItems.itemFromId(id);
        return builder == null ? null : builder.build();
    }

    @Override
    public boolean matches(String id, ItemStack item) {
        return id.equals(NexoItems.idFromItem(item));
    }

    @Override
    public boolean matches(String id, Block block) {
        CustomBlockMechanic mechanic = CustomBlockRegistry.INSTANCE.getMechanic(block);
        return mechanic != null && mechanic.getItemID().equals(id);
    }

    @Override
    public void remove(Block block) {
        NexoBlocks.remove(block.getLocation(), null, Drop.emptyDrop());
    }
}
```

```java
ingenia.registerHook(new NexoHook());
```

- Such a plugin often loads its items after the start of the server. Register the machine when it says so, with
  `NexoItemsLoadedEvent` here. The machines already in the worlds wait for it.
- The own item of the plugin gives a machine too, and only one type of machine can use the same custom block.
- Blocks only: furniture is made of entities, and is not supported.

## A machine of several blocks

```java
ingenia.machine("centrifuge")
        .item("lodestone")
        .structure(structure -> structure
                .layer("CCC",
                       "CCC",
                       "CCC")                                 // the bottom
                .layer("CCC",
                       "C C",
                       "C@C")                                 // the last row is the front
                .layer("CCC",
                       "CCC",
                       "CCC")
                .part('C', Material.IRON_BLOCK, Material.GOLD_BLOCK)) // one or the other
```

- `@` is the machine: the block of `.item(...)`, which holds the content and the save. A space accepts anything.
- `.part('C', "nexo:casing")` takes names too, with the same [hooks](#by-its-name-from-your-configuration).
- It can be built in the four directions, up to 16 blocks around the `@`.
- The layers come first, then at least one part: anything else does not compile.
- Until it is complete, the machine does not work. A click on it shows the missing blocks for five seconds, to this player
  only.
- When its last block is placed, particles draw its edges and a sound is played. `.effect(false)` after the parts, or
  `effect: false` in a file, turns them off.
- Once it is complete, every wall opens the menu and accepts hoppers. Two machines side by side can share a wall.

### One model for the whole structure

With a resource pack, a complete structure can look like one big machine, with textures that go from one block to the
next:

```yaml
structure:
  model: "example:press"                          # up to 3 blocks on each side
  # or
  model: { name: "example:tower", scale: 2 }      # larger: drawn at half its size
```

or `.model("example:press")` and `.model("example:tower", 2)` after the parts.

The model is shown over the blocks while the structure is complete, and disappears as soon as it is not. The blocks stay
behind it: they are broken, clicked and saved as before, whatever plugin they come from.

To draw it:

| | |
|---|---|
| File | An [item model](https://minecraft.wiki/w/Items_model_definition): `example:tower` is `assets/example/items/tower.json` |
| Size | 16 units are one block of the structure, divided by `scale`. The game refuses what goes out of -16 to 32, so 3 blocks. With a `scale` of 2, a block is 8 units and there is room for 6 |
| Origin | The center of the whole structure is the center of the model: 8, 8, 8 |
| Front | The north of the model is the front, the last row of the layers. It turns with the structure |
| The machine | It is covered too: draw it on the model |

A structure of 3 x 3 blocks and 4 high with a `scale` of 2 goes from `[-4, -8, -4]` to `[20, 24, 20]`.
`test-plugin/pack` is this example, ready to copy.

- Draw the exact size: Ingenia makes it a little larger, so that the blocks do not show through.
- The size is the one of all the letters of the layers, holes included. A model with holes shows the blocks behind.
- The whole model has the light of one block: the free one in front of the machine, or else above or beside it.
- The cracks of a block being mined are hidden behind the model.
- Where two structures share a wall, their models are in the same place and flicker.
- A player without the resource pack sees the cube of a missing model: only use it with a required pack.

## The menu

One to six rows of nine letters:

| Letter | Slot |
|---|---|
| `I` | An input. Each one works on its own. Needed by the recipes, not by [your processor](#a-machine-without-input) |
| `O` | An output, at least one. Players can only take from it |
| `F` | The fuel, once, with `.fuel(...)` |
| `A` | The progress: an arrow with a durability bar, or [your own](#the-arrow) |
| space | Nothing |

Any other letter is a decoration, `.decor('#', Material.GRAY_STAINED_GLASS_PANE)`, or a named slot for one item,
`.slot('B', "bottle", Material.GLASS_BOTTLE)`. Without the material, [your processor](#a-slot-for-your-own-items) chooses
what goes in.

### The title

It is written in [MiniMessage](https://docs.papermc.io/adventure/minimessage/), with these placeholders:

| Placeholder | Value |
|---|---|
| `%progress%` | From 0 to 100 |
| `%progress-bar%` | One of the images of `.progressBar(...)`, from empty to full |
| `%time-left%` | Seconds before the end |
| `%fuel%` | Seconds of fuel already burning |

They show the most advanced input. A number aims at one of them: `%progress-3%`. The title is updated every 4 ticks, or
`.refresh(ticks)`, and only when its text changes. Without placeholder, it never moves.

### The arrow

With a resource pack, the item of the `A` slot can change with the progress. It then has no durability bar.

```yaml
menu:
  arrow:
    model: "example:progress_arrow"
    custom-model-data: 0
```

| Field | Code | Value |
|---|---|---|
| `item` | `.arrow(...)` | The item, `arrow` by default. `nexo:arrow` works with a [hook](#by-its-name-from-your-configuration) |
| `model` | `.arrowModel(...)` | Its item model |
| `custom-model-data` | `.arrowModelData(...)` | Its custom model data at 0 %. It grows by 1 for each percent: `1000` goes from `1000` to `1100` |

`item` and `model` can also be a list, from empty to full: `model: ["example:arrow_0", "example:arrow_1"]`.

The example above needs a single file, `assets/example/items/progress_arrow.json`, with a `range_dispatch` on
`custom_model_data`. For a pack that changes the models of a vanilla item, leave `model` out and only use
`custom-model-data`.

## The recipes

```java
.recipe(Material.EGG, 200, ItemStack.of(Material.CHICKEN_SPAWN_EGG))
```

One item of the input gives the results. Call it again for another recipe.

## The processor

For your own items and your own chances, `.processor(...)` replaces the recipes. It is one or the other, and it comes
last: `.register()` does not exist before.

```java
public record CombProcessor(int ticks, double honey) implements Processor {

    @Override
    public boolean accepts(ItemStack item) {
        return isComb(item);
    }

    @Override
    public Optional<Job> next(ItemStack comb, Machine machine) {
        return Optional.of(new Job(1, ticks, done -> {
            List<ItemStack> results = new ArrayList<>(List.of(resourceOf(comb)));
            if (random.nextDouble() < honey && done.take("bottle", 1)) {
                results.add(ItemStack.of(Material.HONEY_BOTTLE));
            }
            return results;
        }));
    }
}
```

- `accepts` says if an item can go in. It is called at each click: keep it fast.
- `next` gives the work of an input: the items consumed, the duration and the results. It can give nothing.
- The code of the results runs **once, at the end**. If it fails, nothing is consumed, not even the bottle.

A job that consumes 0 items leaves the input where it is, and starts again until the outputs are full. Here a chicken
lays without end, and faster when there are several:

```java
public Optional<Job> next(ItemStack chicken, Machine machine) {
    return Optional.of(new Job(0, 6000 / chicken.getAmount(), done -> List.of(dropOf(chicken))));
}
```

The duration is chosen when the work starts: a chicken added later counts from the next one.

### A slot for your own items

`.slot('P', "parent")` has no material: your processor says what it takes, and reads it. The item stays there, unless a
work takes it. Here an egg only hatches next to its parent:

```java
@Override
public boolean accepts(String slot, ItemStack item) {
    return isChicken(item);
}

@Override
public Optional<Job> next(ItemStack egg, Machine machine) {
    ItemStack parent = machine.item("parent");   // a copy, or null
    return parent == null ? Optional.empty() : Optional.of(new Job(1, 200, done -> List.of(childOf(parent))));
}
```

When this item is put, taken or swapped, the works start again. Changing its amount does not.

### A machine without input

With no `I` in the layout, `next` gets an empty item and the work consumes 0. Here a machine empties the one below it,
one item per second:

```java
@Override
public Optional<Job> next(ItemStack nothing, Machine machine) {
    return Optional.of(new Job(0, 20, done -> {
        Machine below = ingenia.at(done.location().getBlock().getRelative(BlockFace.DOWN));
        return below == null ? List.of() : List.of(below.takeOutput(1));
    }));
}
```

- Give a job even when there is nothing to do yet: without one, the machine sleeps until a player clicks in its menu.
- `ingenia.at(block)` gives a loaded machine, or null. Ask again each time rather than keep it.
- `takeOutput(amount)` takes from one output, like a hopper, and is never undone. Call it last: if your code fails after
  it, these items are lost.

## The fuel

`.fuel(Material.COAL, 1600)` gives how long an item lasts. Call it again for another fuel. Without any, the machine works
on its own. Every busy input burns its share: six inputs burn six times faster. Without fuel, the progress stays. An
empty bucket goes to the outputs.

## Around the machines

```java
ingenia.onComplete((machine, results) -> new HatchEvent(machine, results).callEvent());
ingenia.canOpen((player, machine) -> player.hasPermission("incubator.use"));
```

`onComplete` gets copies: changing them changes nothing in the machine.
