package dev.sbbs.client;

/** Carried by a mob's render state: which of SBBS's looks it is to have, if any. */
public interface VoidlingFlag {

	int NONE = 0;
	int EXTREMIST = 1;
	int FANATIC = 2;
	/** Voidgloom Seraph I; II, III and IV are the three numbers after it. */
	int SERAPH = 3;
	/** Revenant Horror I; the four numbers after it are II to IV and the Atoned Horror, its fifth. */
	int REVENANT = 7;
	/** Tarantula Broodfather I; then II to IV and the Primordial, its fifth. */
	int TARANTULA = 12;
	/** Inferno Demonlord I; then II to IV. */
	int DEMONLORD = 17;
	/** Sven Packmaster I; then II to IV and the Packmaster Soul, its fifth. */
	int SVEN = 21;
	/** Riftstalker Bloodfiend I; then II to V. */
	int BLOODFIEND = 26;
	/** The Crypt Ghoul; the Golden Ghoul is the number after it. */
	int GHOUL = 31;
	/** The Zealot of the End; then its Bruiser and the Special one. */
	int ZEALOT = 33;
	int ZEALOT_BRUISER = 34;
	int ZEALOT_SPECIAL = 35;
	int FLAMING_SPIDER = 36;
	/** The Magma Cube Rider: both the cube and what rides it. */
	int MAGMA_RIDER = 37;
	/** The Lapis Zombie of the Deep Caverns. */
	int LAPIS = 38;
	/** The Redstone Piglin of the Deep Caverns. */
	int REDSTONE = 39;
	/** The Emerald Slime of the Deep Caverns. */
	int EMERALD = 40;
	/** The Miner Zombie and the Miner Skeleton, each drawn by its own renderer. */
	int MINER = 41;
	/** Two of the End: the Obsidian Defender, then the Seer. */
	int DEFENDER = 42;
	int SEER = 43;
	/** The Old Wolf of the Ruins. */
	int OLD_WOLF = 44;
	/** Three minibosses of the Crimson Isle; Ashfang's topmost blaze is told apart from the rest. */
	int MAGE_OUTLAW = 45;
	int BARBARIAN_DUKE = 46;
	int ASHFANG = 47;
	int ASHFANG_CROWN = 48;
	/** The other mobs of the Crimson Isle: Bladesoul and the fire riding it. */
	int BLADESOUL = 49;
	int BLADESOUL_FLAME = 50;
	int SPECTRE = 51;
	/** The Kada Knight and the bird under it. */
	int KADA_KNIGHT = 52;
	int KADA_STEED = 53;
	int PACK_CUBE = 54;
	int MAGMA_BOSS = 55;
	int FLARE = 56;
	int FLARE_CROWN = 57;
	int MUSHROOM_BULL = 58;
	/** The Voidling Radical, a guard of the fourth Seraph. */
	int RADICAL = 59;
	/** The Voidling Maniac, another guard of the fourth Seraph. */
	int MANIAC = 60;

	/**
	 * The slayer quests' minibosses, in this order: the Revenant Sycophant, Champion, Deformed, Atoned
	 * Champion and Atoned Revenant; the Tarantula Vermin, Beast, Mutant, Primordial Jockey and
	 * Viscount; the Pack Enforcer, Sven Follower and Alpha; the Voidling Devotee; the Flare,
	 * Kindleheart and Burningsoul Demons. The Radical and the Maniac have numbers of their own.
	 */
	int MINI = 61;
	int DEVOTEE = 74;

/**
	 * Rare mobs and bosses, in this order: Arachne, her brood, the Broodmother, the Endstone Protector,
	 * the Vanquisher, the Headless Horseman, the Minos Inquisitor, the Minos Champion, the Minotaur, the
	 * Gaia Construct, the Siamese Lynx, Thunder, Lord Jawbus, the Automaton, Bal, Yog, the Sludge, Kuudra.
	 */
	int BEAST = 78;
	int BEASTS = 18;

	/** The boss a miniboss serves, at the tier whose bearing it takes; any other kind as it is. */
	static int base(int kind) {
		if (kind < MINI || kind >= MINI + 17) return kind;
		if (kind == DEVOTEE) return kind;
		int[] bosses = {REVENANT + 1, REVENANT + 2, REVENANT + 2, REVENANT + 3, REVENANT + 4,
			TARANTULA + 1, TARANTULA + 2, TARANTULA + 3, TARANTULA + 3, TARANTULA + 4,
			SVEN + 1, SVEN + 2, SVEN + 3, DEVOTEE, DEMONLORD, DEMONLORD + 2, DEMONLORD + 3};
		return bosses[kind - MINI];
	}

	int sbbs$voidling();

	void sbbs$voidling(int kind);
}
