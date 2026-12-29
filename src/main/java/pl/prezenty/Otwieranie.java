package pl.prezenty;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Klikniecie prezentem w ziemie i animacja losowania. */
public final class Otwieranie implements Listener {

    private final JavaPlugin plugin;
    private final Magazyn magazyn;
    private final Map<UUID, Animacja> aktywne = new HashMap<>();

    Otwieranie(JavaPlugin plugin, Magazyn magazyn) {
        this.plugin = plugin;
        this.magazyn = magazyn;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return;
        EquipmentSlot reka = e.getHand();
        if (reka == null) return;
        int poziom = magazyn.poziom(e.getItem());
        if (poziom == 0) return;

        // inny plugin (np. ochrona terenu) mogl juz zablokowac klikniecie
        boolean zablokowane = e.getAction() == Action.RIGHT_CLICK_BLOCK
                && e.useInteractedBlock() == org.bukkit.event.Event.Result.DENY;
        e.setCancelled(true); // prezentu nigdy nie stawiamy jako bloku

        Player gracz = e.getPlayer();
        Block blok = e.getClickedBlock();
        if (zablokowane || !gracz.hasPermission("prezenty.otwieraj")) return;
        if (aktywne.containsKey(gracz.getUniqueId())) return;
        if (blok == null || e.getBlockFace() != BlockFace.UP) {
            blad(gracz, "Kliknij na gorna strone bloku, na ziemi.");
            return;
        }
        if (!blok.getRelative(BlockFace.UP).isPassable() || !blok.getRelative(BlockFace.UP, 2).isPassable()) {
            blad(gracz, "Za malo miejsca nad tym blokiem.");
            return;
        }
        if (magazyn.drop(poziom).isEmpty()) {
            blad(gracz, "Ten prezent jest pusty, zglos to administracji.");
            return;
        }
        double y = Math.max(blok.getBoundingBox().getMaxY(), blok.getY());
        Location ziemia = new Location(blok.getWorld(), blok.getX() + 0.5, y, blok.getZ() + 0.5);
        for (Animacja a : aktywne.values()) {
            if (a.ziemia.getWorld().equals(ziemia.getWorld()) && a.ziemia.distanceSquared(ziemia) < 6) {
                blad(gracz, "Obok ktos wlasnie otwiera prezent.");
                return;
            }
        }

        ItemStack wRece = gracz.getInventory().getItem(reka);
        ItemStack wyglad = wRece.clone();
        wyglad.setAmount(1);
        wRece.setAmount(wRece.getAmount() - 1);
        gracz.getInventory().setItem(reka, wRece);

        Animacja a = new Animacja(gracz, poziom, ziemia, wyglad);
        aktywne.put(gracz.getUniqueId(), a);
        a.start();
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (magazyn.poziom(e.getItemInHand()) != 0) e.setCancelled(true);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (magazyn.poziom(item) != 0) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Animacja a = aktywne.get(e.getPlayer().getUniqueId());
        if (a != null) a.zakoncz(); // nagroda trafia do eq przed wyjsciem
    }

    void zakonczWszystkie() {
        new ArrayList<>(aktywne.values()).forEach(Animacja::zakoncz);
    }

    private static void blad(Player gracz, String tekst) {
        gracz.sendActionBar(Component.text(tekst, NamedTextColor.RED));
    }

    private static Component opis(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        Component nazwa = meta != null && meta.hasDisplayName()
                ? meta.displayName()
                : Component.translatable(item.translationKey(), NamedTextColor.WHITE);
        return item.getAmount() > 1
                ? nazwa.append(Component.text(" x" + item.getAmount(), NamedTextColor.YELLOW))
                : nazwa;
    }

    private static Transformation forma(float skala, float przechyl) {
        return new Transformation(new Vector3f(), new Quaternionf().rotateZ(przechyl),
                new Vector3f(skala, skala, skala), new Quaternionf());
    }

    private static void plynnie(Display d, Transformation t, int tiki) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(tiki);
        d.setTransformation(t);
    }

    private final class Animacja extends BukkitRunnable {

        private static final int START = 20;
        private static final int KONIEC_PO_WYGRANEJ = 60;
        // co ile tikow zmienia sie przedmiot: szybko na poczatku, coraz wolniej
        private static final int[] TEMPO = {2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 4, 4, 4, 4, 6, 6, 6, 9, 9, 12};

        final Player gracz;
        final Location ziemia;
        private final int poziom;
        private final ItemStack wyglad;
        private final ItemStack wygrana;
        private final List<ItemStack> pula = new ArrayList<>();
        private final List<ItemDisplay> pierscien = new ArrayList<>();
        private final List<Display> wszystkie = new ArrayList<>();
        private ItemDisplay pudelko;
        private ItemDisplay losowany;
        private TextDisplay napis;

        private int tik = 0;
        private int krok = 0;
        private int nastepnaZmiana = START;
        private int tikWygranej = -1;
        private double kat = 0;
        private boolean wydana = false;

        Animacja(Player gracz, int poziom, Location ziemia, ItemStack wyglad) {
            this.gracz = gracz;
            this.poziom = poziom;
            this.ziemia = ziemia;
            this.wyglad = wyglad;
            // wynik i pula sa ustalane od razu: edycja dropu w trakcie nic nie psuje
            this.wygrana = magazyn.losuj(poziom);
            magazyn.drop(poziom).forEach(w -> pula.add(w.item.clone()));
            Collections.shuffle(pula);
        }

        void start() {
            pudelko = item(punkt(0.45), wyglad, 0.01f);
            dzwiek(Sound.BLOCK_CHEST_LOCKED, 0.8f, 1.2f);
            runTaskTimer(plugin, 1L, 1L);
        }

        @Override
        public void run() {
            tik++;
            World swiat = ziemia.getWorld();
            if (tik == 2) plynnie(pudelko, forma(1.6f, 0), 12);

            // snieg i kolorowa obrecz na ziemi
            swiat.spawnParticle(Particle.SNOWFLAKE, punkt(1.8), 2, 0.8, 0.5, 0.8, 0.01);
            for (int i = 0; i < 3; i++) {
                double k = tik * 0.2 + i * Math.PI * 2 / 3;
                Color kolor = i == 0 ? Color.RED : i == 1 ? Color.LIME : Color.YELLOW;
                swiat.spawnParticle(Particle.DUST, ziemia.clone().add(Math.cos(k) * 0.9, 0.1, Math.sin(k) * 0.9),
                        1, new Particle.DustOptions(kolor, 1.1f));
            }

            if (tikWygranej >= 0) {
                po();
                return;
            }
            if (tik < START) return;
            if (tik == START) pokazLosowanie();

            // podskakiwanie pudelka
            if (tik % 3 == 0) plynnie(pudelko, forma(1.6f, (tik / 3) % 2 == 0 ? 0.14f : -0.14f), 3);

            // karuzela zwalnia razem z losowaniem
            kat += 0.22 * (1.0 - 0.85 * krok / TEMPO.length);
            for (int i = 0; i < pierscien.size(); i++) {
                double k = kat + i * Math.PI * 2 / pierscien.size();
                Location l = punkt(1.25 + Math.sin(k * 2) * 0.08).add(Math.cos(k) * 0.95, 0, Math.sin(k) * 0.95);
                l.setYaw((float) Math.toDegrees(k) - 90);
                pierscien.get(i).teleport(l);
            }

            if (tik >= nastepnaZmiana) {
                if (krok == TEMPO.length) {
                    wygrana();
                    return;
                }
                ItemStack teraz = krok == TEMPO.length - 1 ? wygrana : pula.get(krok % pula.size());
                losowany.setItemStack(teraz);
                napis.text(opis(teraz));
                plynnie(losowany, forma(1.1f, 0), 1);
                dzwiek(Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 0.8f + 1.2f * krok / TEMPO.length);
                nastepnaZmiana = tik + TEMPO[krok];
                krok++;
            }
        }

        private void pokazLosowanie() {
            int ile = Math.min(8, pula.size());
            for (int i = 0; i < ile; i++) pierscien.add(item(punkt(1.25), pula.get(i), 0.55f));
            losowany = item(punkt(1.7), pula.get(0), 1.1f);
            napis = ziemia.getWorld().spawn(punkt(2.3), TextDisplay.class, t -> {
                t.setPersistent(false);
                t.setBillboard(Display.Billboard.CENTER);
                t.setBackgroundColor(Color.fromARGB(150, 20, 20, 40));
                t.text(Component.text("Losowanie...", NamedTextColor.AQUA));
            });
            wszystkie.add(napis);
            dzwiek(Sound.BLOCK_CHEST_OPEN, 1f, 1.1f);
        }

        private void wygrana() {
            tikWygranej = tik;
            pierscien.forEach(Display::remove);
            losowany.setItemStack(wygrana);
            plynnie(losowany, forma(1.8f, 0), 8);
            plynnie(pudelko, forma(0.01f, 0), 8);
            napis.text(Magazyn.gradient("\u2726 WYGRANA \u2726", 0xFFD700, 0xFF6B6B)
                    .appendNewline().append(opis(wygrana)));

            World swiat = ziemia.getWorld();
            swiat.spawnParticle(Particle.TOTEM_OF_UNDYING, punkt(1.2), 60, 0.3, 0.3, 0.3, 0.4);
            swiat.spawnParticle(Particle.FIREWORK, punkt(1.7), 40, 0.1, 0.1, 0.1, 0.15);
            dzwiek(Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f);
            dzwiek(poziom == 3 ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
            wydaj();
        }

        private void po() {
            int minelo = tik - tikWygranej;
            Location l = punkt(1.7 + Math.sin(minelo * 0.15) * 0.08);
            l.setYaw(minelo * 9f);
            losowany.teleport(l);
            if (minelo % 4 == 0) ziemia.getWorld().spawnParticle(Particle.END_ROD, l, 4, 0.35, 0.35, 0.35, 0.01);
            if (minelo >= KONIEC_PO_WYGRANEJ) zakoncz();
        }

        private void wydaj() {
            if (wydana) return;
            wydana = true;
            if (gracz.isDead()) {
                ziemia.getWorld().dropItem(punkt(0.3), wygrana.clone()).setOwner(gracz.getUniqueId());
            } else {
                Magazyn.dajLubUpusc(gracz, wygrana.clone());
            }
            gracz.sendMessage(Component.text("[Prezenty] ", NamedTextColor.GOLD)
                    .append(Component.text("Z ", NamedTextColor.GREEN))
                    .append(Magazyn.nazwa(poziom))
                    .append(Component.text(" wylosowano: ", NamedTextColor.GREEN))
                    .append(opis(wygrana)));
        }

        void zakoncz() {
            wydaj();
            cancel();
            wszystkie.forEach(Display::remove);
            aktywne.remove(gracz.getUniqueId());
        }

        private ItemDisplay item(Location gdzie, ItemStack stack, float skala) {
            ItemDisplay d = ziemia.getWorld().spawn(gdzie, ItemDisplay.class, x -> {
                x.setPersistent(false); // nie zostaje w swiecie po restarcie
                x.setItemStack(stack);
                x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                x.setTransformation(forma(skala, 0));
                x.setTeleportDuration(2);
            });
            wszystkie.add(d);
            return d;
        }

        private Location punkt(double wysokosc) {
            return ziemia.clone().add(0, wysokosc, 0);
        }

        private void dzwiek(Sound s, float glosnosc, float ton) {
            ziemia.getWorld().playSound(ziemia, s, glosnosc, ton);
        }
    }
}
