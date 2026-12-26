def sub(p,a,b):
    s=open(p).read(); assert a in s,(p,a); open(p,'w').write(s.replace(a,b,1))
c='Combat.java'
sub(c,'    public record Parry()','''    /** Set while a red (dodge only) attack deals its damage. */
    public static boolean unparryable;

    public record Attack(int slot) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Attack> TYPE = new CustomPacketPayload.Type<>(Dragonfall.id("mount_attack"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Attack> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Attack::slot, Attack::new);
        @Override public CustomPacketPayload.Type<Attack> type() { return TYPE; }
    }

    public record Parry()''')
sub(c,'import net.minecraft.network.chat.Component;\n','import net.minecraft.network.codec.ByteBufCodecs;\n')
sub(c,'PayloadTypeRegistry.serverboundPlay().register(Dash.TYPE, Dash.CODEC);','''PayloadTypeRegistry.serverboundPlay().register(Dash.TYPE, Dash.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Attack.TYPE, Attack.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Attack.TYPE, (payload, context) -> {
            if (context.player().getVehicle() instanceof DragonEntity d && d.isOwner(context.player())) d.riderMove(context.player(), payload.slot());
        });''')
sub(c,'if (!within(PARRY, p, WINDOW)) return true;','if (unparryable || !within(PARRY, p, WINDOW)) return true;')
for k,w,a,b in (('MOON_HARE',6,2,3),('CRAG_LIZARD',15,1,2),('MIRE_BOAR',5,2,3)):
    sub(c,'    }\n\n    private static void start(','''        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.%s,
                Content.CREATURES.get(Creature.Kind.%s), %d, %d, %d);
    }

    private static void start('''%('MONSTER' if k=='CRAG_LIZARD' else 'CREATURE',k,w,a,b))
s=open(c).read(); i=s.index('        if (foe instanceof DragonEntity dragon'); j=s.rindex('    }\n}')
s=s[:i]+'''        if (foe instanceof Boss boss) boss.parriedBy(p);
        if (!(foe instanceof Boss)) {
            foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 3));
            Vec3 away = foe.position().subtract(p.position()).normalize();
            foe.push(away.x * 0.6, 0.2, away.z * 0.6);
        }
'''+s[j:]
s=s.replace('    private static final Map<UUID, Integer> POSTURE = new HashMap<>();\n','')
open(c,'w').write(s)
sub('Content.java','private static Block register(','static Block register(')
sub('Dragonfall.java','Combat.init();','Arena.init();\n        Combat.init();\n        Events.init();')
sub('client/DragonfallClient.java','CombatClient.register();','''CombatClient.register();
        BossHud.register();
        EntityRendererRegistry.register(Arena.KNIGHT, KnightRenderer::new);''')
q='Creature.java'
sub(q,'0.9f, 1.1f, 24, 5, 0.33);','''0.9f, 1.1f, 24, 5, 0.33),
        MOON_HARE("moon_hare", 0.6f, 0.7f, 8, 1, 0.34), CRAG_LIZARD("crag_lizard", 1.2f, 0.8f, 30, 6, 0.25), MIRE_BOAR("mire_boar", 1.1f, 1.1f, 32, 6, 0.25);''')
sub(q,'|| id.equals("wild_wolf");','|| id.equals("wild_wolf") || id.equals("crag_lizard");')
sub(q,'case FROST_STAG -> SoundEvents.DONKEY_AMBIENT;','case MOON_HARE -> SoundEvents.FOX_AMBIENT; case CRAG_LIZARD -> SoundEvents.HOGLIN_AMBIENT; case MIRE_BOAR -> SoundEvents.HOGLIN_AMBIENT;\n            case FROST_STAG -> SoundEvents.DONKEY_AMBIENT;')
d='client/DragonfallClient.java'
sub(d,'k == dev.dragonfall.Creature.Kind.WILD_WOLF','k.ordinal() >= dev.dragonfall.Creature.Kind.WILD_WOLF.ordinal()')
