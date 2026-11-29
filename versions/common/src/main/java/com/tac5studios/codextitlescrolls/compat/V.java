package com.tac5studios.codextitlescrolls.compat;

/** Picks the {@link Compat} and {@link ClientCompat} for the Minecraft version the game runs. */
public final class V {

    public static final Compat C = load(server());

    private static ClientCompat client;

    private V() {}

    /** Only called on the client, so dedicated servers never load client classes. */
    public static ClientCompat client() {
        if (client == null) client = load(clientName());
        return client;
    }

    private static boolean has(String cls) {
        try {
            Class.forName(cls, false, V.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private static String server() {
        if (has("net.minecraft.server.permissions.PermissionSet")) return "v11.Compat11";          // 1.21.11
        if (has("net.minecraft.server.players.NameAndId")) return "v9.Compat9";                     // 1.21.9 - 1.21.10
        if (has("net.minecraft.world.level.storage.ValueOutput")) return "v6.Compat6";              // 1.21.6 - 1.21.8
        if (has("net.minecraft.world.entity.animal.sheep.Sheep")) return "v5.Compat5";              // 1.21.5
        return "v3.Compat3";                                                                         // 1.21.3 - 1.21.4
    }

    private static String clientName() {
        if (has("net.minecraft.server.permissions.PermissionSet")) return "v11.Client11";          // 1.21.11
        if (has("net.minecraft.client.input.MouseButtonEvent")) return "v9.Client9";                // 1.21.9 - 1.21.10
        if (has("net.neoforged.neoforge.client.network.ClientPacketDistributor")) return "v7.Client7"; // 1.21.7 - 1.21.8
        if (has("net.minecraft.world.level.storage.ValueOutput")) return "v6.Client6";              // 1.21.6
        if (has("net.minecraft.world.entity.animal.sheep.Sheep")) return "v5.Client5";              // 1.21.5
        return "v3.Client3";                                                                         // 1.21.3 - 1.21.4
    }

    @SuppressWarnings("unchecked")
    private static <T> T load(String impl) {
        try {
            return (T) Class.forName("com.tac5studios.codextitlescrolls.compat." + impl, true, V.class.getClassLoader())
                    .getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("[TitleScrolls] No support for this Minecraft version (" + impl + ")", e);
        }
    }
}
