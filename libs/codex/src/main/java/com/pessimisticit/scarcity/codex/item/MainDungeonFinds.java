package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;

/**
 * What lies on the floors of the main dungeon: every item but by-products ({@link Rubble}), plain ones the commonest,
 * each at home about where a character is ready for it. A new item is one line here.
 */
public final class MainDungeonFinds {

    /** Each item under its rarity. */
    public static final Map<Rarity, List<Find>> FINDS = Map.of(
            Rarity.COMMON, List.of(
                    new Find(Pebble.PROTOTYPE, 1.0, 10),
                    new Find(Dart.PROTOTYPE, 1.0, 8),
                    new Find(Rock.PROTOTYPE, 1.0, 5),
                    new Find(Dagger.PROTOTYPE, 1.0),
                    new Find(LeatherCap.PROTOTYPE, 1.0),
                    new Find(LeatherGloves.PROTOTYPE, 1.0),
                    new Find(LeatherBoots.PROTOTYPE, 1.0),
                    new Find(Cloak.PROTOTYPE, 1.0),
                    new Find(PotionOfHealing.PROTOTYPE, 1.5),
                    new Find(LeatherLeggings.PROTOTYPE, 2.0),
                    new Find(ShortSword.PROTOTYPE, 2.0),
                    new Find(Javelin.PROTOTYPE, 2.0),
                    new Find(Buckler.PROTOTYPE, 2.0),
                    new Find(LeatherArmour.PROTOTYPE, 2.0),
                    new Find(Spear.PROTOTYPE, 3.0),
                    new Find(Mace.PROTOTYPE, 4.0),
                    new Find(RoundShield.PROTOTYPE, 4.0),
                    new Find(OpenHelm.PROTOTYPE, 5.0),
                    new Find(Longsword.PROTOTYPE, 6.0),
                    new Find(RingMail.PROTOTYPE, 6.0),
                    new Find(ChainMail.PROTOTYPE, 9.0),
                    new Find(KiteShield.PROTOTYPE, 9.0)),
            Rarity.UNCOMMON, List.of(
                    new Find(PotionOfAccuracy.PROTOTYPE, 1.0),
                    new Find(PotionOfDodging.PROTOTYPE, 1.0),
                    new Find(PotionOfStealth.PROTOTYPE, 1.0),
                    new Find(PotionOfKeenEars.PROTOTYPE, 1.0),
                    new Find(Knife.PROTOTYPE, 1.0),
                    new Find(Club.PROTOTYPE, 1.0),
                    new Find(PaddedArmour.PROTOTYPE, 1.0),
                    new Find(PotionOfRegeneration.PROTOTYPE, 2.0),
                    new Find(PotionOfEagleEyes.PROTOTYPE, 2.0),
                    new Find(PotionOfCleaving.PROTOTYPE, 2.0),
                    new Find(Hatchet.PROTOTYPE, 2.0),
                    new Find(Quarterstaff.PROTOTYPE, 2.0),
                    new Find(PotionOfStoneShell.PROTOTYPE, 3.0),
                    new Find(PotionOfHaste.PROTOTYPE, 3.0),
                    new Find(PotionOfBerserkRage.PROTOTYPE, 3.0),
                    new Find(Dirk.PROTOTYPE, 3.0),
                    new Find(Sabre.PROTOTYPE, 4.0),
                    new Find(GreatClub.PROTOTYPE, 4.0),
                    new Find(StuddedArmour.PROTOTYPE, 4.0),
                    new Find(Flail.PROTOTYPE, 5.0),
                    new Find(Coif.PROTOTYPE, 5.0),
                    new Find(Rapier.PROTOTYPE, 6.0),
                    new Find(BattleAxe.PROTOTYPE, 6.0),
                    new Find(Warhammer.PROTOTYPE, 6.0),
                    new Find(MorningStar.PROTOTYPE, 7.0),
                    new Find(Glaive.PROTOTYPE, 7.0),
                    new Find(Pike.PROTOTYPE, 7.0),
                    new Find(MailChausses.PROTOTYPE, 7.0),
                    new Find(Broadsword.PROTOTYPE, 8.0),
                    new Find(IronBoots.PROTOTYPE, 8.0),
                    new Find(Halberd.PROTOTYPE, 9.0),
                    new Find(Gauntlets.PROTOTYPE, 9.0),
                    new Find(Brigandine.PROTOTYPE, 9.0),
                    new Find(Greatsword.PROTOTYPE, 10.0),
                    new Find(GreatAxe.PROTOTYPE, 10.0),
                    new Find(ScaleArmour.PROTOTYPE, 10.0),
                    new Find(GreatHelm.PROTOTYPE, 11.0),
                    new Find(Greaves.PROTOTYPE, 11.0),
                    new Find(TowerShield.PROTOTYPE, 12.0)),
            Rarity.RARE, List.of(
                    new Find(CopperRing.PROTOTYPE, 1.0),
                    new Find(CopperBracelet.PROTOTYPE, 1.0),
                    new Find(Amulet.PROTOTYPE, 2.0),
                    new Find(SpikedCollar.PROTOTYPE, 2.0),
                    new Find(PotionOfExperience.PROTOTYPE, 4.0),
                    new Find(HideBarding.PROTOTYPE, 4.0),
                    new Find(PotionOfStrength.PROTOTYPE, 5.0),
                    new Find(PotionOfLife.PROTOTYPE, 5.0),
                    new Find(GreatFlail.PROTOTYPE, 10.0),
                    new Find(Maul.PROTOTYPE, 11.0),
                    new Find(PlateArmour.PROTOTYPE, 14.0)));

    private MainDungeonFinds() {
    }
}
