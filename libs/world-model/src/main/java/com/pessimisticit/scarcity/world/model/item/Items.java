package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Item;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Every item class: the items of the game ({@code ItemPrototypes} checks each blank and names it its prototype). */
public final class Items {

    private Items() {
    }

    /** A blank of every item class, made afresh, not checked yet: its prototype's values. */
    public static List<Item> blanks() {
        return Stream.<Supplier<Item>>of(
                Amulet::new, BattleAxe::new, Brigandine::new, Broadsword::new, Buckler::new, ChainMail::new,
                Cloak::new, Club::new, Coif::new, CopperBracelet::new, CopperRing::new, Dagger::new, Dirk::new,
                Flail::new, Gauntlets::new, Glaive::new, GreatAxe::new, GreatClub::new, GreatFlail::new,
                GreatHelm::new, Greatsword::new, Greaves::new, Halberd::new, Hatchet::new, HideBarding::new,
                IronBoots::new, Javelin::new, KiteShield::new, Knife::new, LeatherArmour::new, LeatherBoots::new,
                LeatherCap::new, LeatherGloves::new, LeatherLeggings::new, Longsword::new, Mace::new,
                MailChausses::new, Maul::new, MorningStar::new, OpenHelm::new, PaddedArmour::new, Pebble::new,
                Pike::new, PlateArmour::new, Quarterstaff::new, Rapier::new, RingMail::new, RoundShield::new,
                Rubble::new, Sabre::new, ScaleArmour::new, ShortSword::new, Spear::new, SpikedCollar::new,
                StuddedArmour::new, TowerShield::new, Warhammer::new)
                .map(Supplier::get)
                .toList();
    }
}
