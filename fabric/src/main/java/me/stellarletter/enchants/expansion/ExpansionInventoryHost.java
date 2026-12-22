package me.stellarletter.enchants.expansion;

/** Implemented by the InventoryMenu mixin to mark whether the expansion slots were appended. */
public interface ExpansionInventoryHost {
    boolean roadtoloop$hasExpansionSlots();

    void roadtoloop$markExpansionSlots();
}
