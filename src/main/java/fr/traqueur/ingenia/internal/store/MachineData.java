package fr.traqueur.ingenia.internal.store;

import org.bukkit.NamespacedKey;

import java.util.List;
import java.util.Map;

/**
 * What is saved of a machine. The storage knows nothing else.
 *
 * <p>A slot is named after its role ("input.0", "output.3", "bottle"), so the menu can change. {@code sources} keeps the
 * item each progress comes from.
 *
 * <p>{@code direction} is the one of its structure, or -1 while it is not complete.
 *
 * <p>The bytes come from {@link SlotCache}, which gives the same array as long as the item is the same: two equal data
 * mean that there is nothing to write.
 */
public record MachineData(NamespacedKey type, int direction, int fuel, List<Integer> progress, Map<String, StoredItem> sources,
                          Map<String, StoredItem> slots, Map<String, StoredItem> pending) {}
