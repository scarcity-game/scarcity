package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Item;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Every item class: a blank of each, made afresh. A new item is one line here. */
public final class ItemList {

    private final List<Item> blanks;

    /** Makes a blank of every item class. */
    public ItemList() {
        this.blanks = Stream.<Supplier<Item>>of(
                Amulet::new, BattleAxe::new, Brigandine::new, Broadsword::new, Buckler::new, ChainMail::new,
                Cloak::new, Club::new, Coif::new, CopperBracelet::new, CopperRing::new, Dagger::new, Dart::new,
                Dirk::new,
                Flail::new, Gauntlets::new, Glaive::new, GreatAxe::new, GreatClub::new, GreatFlail::new,
                GreatHelm::new, Greatsword::new, Greaves::new, Halberd::new, Hatchet::new, HideBarding::new,
                IronBoots::new, Javelin::new, KiteShield::new, Knife::new, LeatherArmour::new, LeatherBoots::new,
                LeatherCap::new, LeatherGloves::new, LeatherLeggings::new, Longsword::new, Mace::new,
                MailChausses::new, Maul::new, MorningStar::new, OpenHelm::new, PaddedArmour::new, Pebble::new,
                Pike::new, PlateArmour::new, PotionOfAccuracy::new, PotionOfBerserkRage::new,
                PotionOfCleaving::new, PotionOfDodging::new, PotionOfEagleEyes::new,
                PotionOfExperience::new, PotionOfHaste::new, PotionOfHealing::new,
                PotionOfKeenEars::new, PotionOfLife::new, PotionOfRegeneration::new,
                PotionOfStealth::new, PotionOfStoneShell::new, PotionOfStrength::new,
                Quarterstaff::new, Quintessence::new, Rapier::new, RingMail::new, Rock::new,
                RoundShield::new,
                Rubble::new, Sabre::new, ScaleArmour::new, ShortSword::new, Spear::new, SpikedCollar::new,
                StuddedArmour::new, TowerShield::new, Warhammer::new)
                .map(Supplier::get)
                .toList();
    }

    /** A blank of every item class, not checked yet. */
    public List<Item> all() {
        return blanks;
    }
}
