package pl.prezenty;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Drop, wyglad i tworzenie przedmiotow prezentow. */
public final class Magazyn {

    public static final int POZIOMY = 3;
    public static final int MAX_DROP = 45;

    public static final class Wpis {
        final ItemStack item;
        int waga;

        Wpis(ItemStack item, int waga) {
            this.item = item;
            this.waga = Math.max(1, waga);
        }
    }

    private final JavaPlugin plugin;
    private final File plik;
    private final NamespacedKey klucz;
    private final Map<Integer, List<Wpis>> dropy = new LinkedHashMap<>();
    private final Map<Integer, ItemStack> wyglady = new LinkedHashMap<>();
    private boolean wolnoZapisywac = true;

    Magazyn(JavaPlugin plugin) {
        this.plugin = plugin;
        this.plik = new File(plugin.getDataFolder(), "drop.yml");
        this.klucz = new NamespacedKey(plugin, "poziom");
    }

    void wczytaj() {
        domyslne();
        if (!plik.exists()) {
            zapisz();
            return;
        }
        YamlConfiguration yml = new YamlConfiguration();
        try {
            yml.load(plik);
        } catch (IOException | InvalidConfigurationException e) {
            wolnoZapisywac = false; // nie nadpisujemy uszkodzonego pliku
            plugin.getLogger().severe("Nie mozna wczytac drop.yml, plik zostaje bez zmian: " + e.getMessage());
            return;
        }
        for (int p = 1; p <= POZIOMY; p++) {
            ItemStack wyglad = yml.getItemStack(p + ".wyglad");
            // stary domyslny wyglad poziomu 1 (skrzynka) zastepuje trapdoor
            boolean staraSkrzynka = p == 1 && wyglad != null && wyglad.getType() == Material.CHEST;
            if (wyglad != null && !staraSkrzynka) wyglady.put(p, wyglad);
            if (!yml.contains(p + ".drop")) continue;
            List<Wpis> lista = new ArrayList<>();
            for (Map<?, ?> m : yml.getMapList(p + ".drop")) {
                if (m.get("item") instanceof ItemStack item && m.get("waga") instanceof Number waga) {
                    if (lista.size() < MAX_DROP) lista.add(new Wpis(item, waga.intValue()));
                }
            }
            dropy.put(p, lista);
        }
    }

    void zapisz() {
        if (!wolnoZapisywac) return;
        YamlConfiguration yml = new YamlConfiguration();
        for (int p = 1; p <= POZIOMY; p++) {
            yml.set(p + ".wyglad", wyglady.get(p));
            List<Map<String, Object>> lista = new ArrayList<>();
            for (Wpis w : dropy.get(p)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("item", w.item);
                m.put("waga", w.waga);
                lista.add(m);
            }
            yml.set(p + ".drop", lista);
        }
        try {
            plugin.getDataFolder().mkdirs();
            File tmp = new File(plugin.getDataFolder(), "drop.yml.tmp");
            yml.save(tmp);
            Files.move(tmp.toPath(), plik.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie mozna zapisac drop.yml: " + e.getMessage());
        }
    }

    private void domyslne() {
        wyglady.put(1, new ItemStack(Material.OAK_TRAPDOOR));
        wyglady.put(2, new ItemStack(Material.TRAPPED_CHEST));
        wyglady.put(3, new ItemStack(Material.ENDER_CHEST));
        dropy.put(1, new ArrayList<>(List.of(
                wpis(Material.COOKIE, 16, 35), wpis(Material.IRON_INGOT, 8, 35),
                wpis(Material.GOLD_INGOT, 4, 20), wpis(Material.DIAMOND, 1, 10))));
        dropy.put(2, new ArrayList<>(List.of(
                wpis(Material.EXPERIENCE_BOTTLE, 16, 30), wpis(Material.EMERALD, 8, 30),
                wpis(Material.DIAMOND, 3, 25), wpis(Material.GOLDEN_APPLE, 2, 15))));
        dropy.put(3, new ArrayList<>(List.of(
                wpis(Material.DIAMOND_BLOCK, 2, 35), wpis(Material.TOTEM_OF_UNDYING, 1, 25),
                wpis(Material.NETHERITE_INGOT, 1, 20), wpis(Material.ENCHANTED_GOLDEN_APPLE, 1, 12),
                wpis(Material.ELYTRA, 1, 8))));
    }

    private static Wpis wpis(Material m, int ilosc, int waga) {
        return new Wpis(new ItemStack(m, ilosc), waga);
    }

    List<Wpis> drop(int poziom) {
        return dropy.get(poziom);
    }

    int sumaWag(int poziom) {
        return dropy.get(poziom).stream().mapToInt(w -> w.waga).sum();
    }

    /** Losowanie wazone. Lista nie moze byc pusta. */
    ItemStack losuj(int poziom) {
        int los = ThreadLocalRandom.current().nextInt(sumaWag(poziom));
        for (Wpis w : dropy.get(poziom)) {
            los -= w.waga;
            if (los < 0) return w.item.clone();
        }
        throw new IllegalStateException("Pusty drop");
    }

    void ustawWyglad(int poziom, ItemStack item) {
        ItemStack kopia = item.clone();
        kopia.setAmount(1);
        wyglady.put(poziom, kopia);
        zapisz();
    }

    /** Gradient litera po literze. */
    static Component gradient(String tekst, int od, int doKoloru) {
        Component wynik = Component.empty().decoration(TextDecoration.ITALIC, false);
        int n = Math.max(1, tekst.length() - 1);
        for (int i = 0; i < tekst.length(); i++) {
            TextColor kolor = TextColor.lerp((float) i / n, TextColor.color(od), TextColor.color(doKoloru));
            wynik = wynik.append(Component.text(String.valueOf(tekst.charAt(i)), kolor));
        }
        return wynik;
    }

    static Component linia(String tekst, TextColor kolor) {
        return Component.text(tekst, kolor).decoration(TextDecoration.ITALIC, false);
    }

    static Component nazwa(int poziom) {
        return gradient("Prezent ", 0x55CCFF, 0xAAEEFF).decorate(TextDecoration.BOLD)
                .append(linia("\u2605".repeat(poziom), NamedTextColor.YELLOW))
                .append(linia("\u2606".repeat(POZIOMY - poziom), NamedTextColor.DARK_GRAY));
    }

    ItemStack prezent(int poziom, int ilosc) {
        ItemStack item = wyglady.get(poziom).clone();
        item.setAmount(ilosc);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(nazwa(poziom));
        meta.lore(List.of(
                Component.empty(),
                gradient("Jest to \u015bwi\u0105teczny prezent", 0x7CFC9A, 0x55FFFF),
                gradient("zdobyty z mini eventu \u015bwi\u0105tecznego", 0x55FFFF, 0xC79BFF),
                Component.empty(),
                linia("\u25b6 Kliknij PPM na ziemi, aby otworzy\u0107", TextColor.color(0xFFD166))));
        meta.setEnchantmentGlintOverride(true);
        // modele 3D z paczki zasobow; wlasny wyglad z GUI (inny przedmiot) zostaje bez zmian
        Material domyslny = poziom == 1 ? Material.OAK_TRAPDOOR : poziom == 2 ? Material.TRAPPED_CHEST : Material.ENDER_CHEST;
        if (item.getType() == domyslny) meta.setItemModel(new NamespacedKey("prezenty", "prezent_" + poziom));
        meta.getPersistentDataContainer().set(klucz, PersistentDataType.INTEGER, poziom);
        item.setItemMeta(meta);
        return item;
    }

    /** 0 = to nie jest prezent. */
    int poziom(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer p = item.getItemMeta().getPersistentDataContainer().get(klucz, PersistentDataType.INTEGER);
        return p != null && p >= 1 && p <= POZIOMY ? p : 0;
    }

    void dajPrezent(Player gracz, int poziom, int ilosc) {
        dajLubUpusc(gracz, prezent(poziom, ilosc));
    }

    static void dajLubUpusc(Player gracz, ItemStack item) {
        gracz.getInventory().addItem(item).values()
                .forEach(reszta -> gracz.getWorld().dropItem(gracz.getLocation(), reszta).setOwner(gracz.getUniqueId()));
    }
}
