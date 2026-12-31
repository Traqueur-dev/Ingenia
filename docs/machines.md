# Machines

## The block

`.item(...)` is the item to place, and its material is the block. Give the players the one of `type.item()`: Ingenia marks it, so an
ordinary block of the same material stays an ordinary block. Commands and recipes are up to your plugin.

Refused, with a message: blocks with their own content (chest, furnace, sign...), blocks that fall, leaves, doors and
beds, and blocks without a full support such as torches.

The name given to `ingenia.machine("incubator")` is saved with the machines. Do not change it.

## The menu

One to six rows of nine letters:

| Letter | Slot |
|---|---|
| `I` | An input. Each one works on its own |
| `O` | An output. Players can only take from it |
| `F` | The fuel, once, with `.fuel(...)` |
| `A` | The progress: an arrow with a durability bar |
| space | Nothing |

Any other letter is a decoration, `.decor('#', Material.GRAY_STAINED_GLASS_PANE)`, or a named slot for one item,
`.slot('B', "bottle", Material.GLASS_BOTTLE)`.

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

## The recipes

```java
.recipe(Material.EGG, 200, ItemStack.of(Material.CHICKEN_SPAWN_EGG))
```

For your own items and your own chances, give the code instead:

```java
.recipe(item -> isComb(item), 200, (comb, machine) -> {
    List<ItemStack> results = new ArrayList<>(List.of(resourceOf(comb)));
    if (random.nextDouble() < 0.25 && machine.take("bottle", 1)) {
        results.add(ItemStack.of(Material.HONEY_BOTTLE));
    }
    return results;
})
```

- The first part says if an item can go in. It is called at each click: keep it fast.
- The last part runs **once, at the end**. If it fails, nothing is consumed, not even the bottle.
- One item of the input is used each time. The first recipe that accepts it is chosen.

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
