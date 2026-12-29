package pl.prezenty;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Menu /prezent i edytor dropu. Wszystkie klikniecia sa anulowane, wiec nic nie da sie zduplikowac. */
public final class Gui implements Listener {

    /** poziom 0 = menu glowne */
    static final class Widok implements InventoryHolder {
        final int poziom;
        Inventory inv;

        Widok(int poziom) {
            this.poziom = poziom;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private static final int WSTECZ = 45, WYGLAD = 47, POMOC = 49, WEZ = 53;

    private final JavaPlugin plugin;
    private final Magazyn magazyn;

    Gui(JavaPlugin plugin, Magazyn magazyn) {
        this.plugin = plugin;
        this.magazyn = magazyn;
    }

    void otworzMenu(Player gracz) {
        Widok w = new Widok(0);
        w.inv = Bukkit.createInventory(w, 27, Magazyn.gradient("\u2744 \u015awi\u0105teczne prezenty \u2744", 0xC0392B, 0x1E8449));
        for (int i = 0; i < 27; i++) {
            Material szyba = i % 2 == 0 ? Material.RED_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE;
            w.inv.setItem(i, ikona(szyba, Component.text(" "), List.of()));
        }
        for (int p = 1; p <= Magazyn.POZIOMY; p++) {
            ItemStack item = magazyn.prezent(p, 1);
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = new ArrayList<>(meta.lore().subList(0, 4));
            lore.add(Magazyn.linia("Rzeczy w skrzynce: " + magazyn.drop(p).size(), NamedTextColor.GRAY));
            lore.add(Magazyn.linia("LPM - edytuj drop", NamedTextColor.GREEN));
            lore.add(Magazyn.linia("PPM - we\u017a ten prezent", NamedTextColor.AQUA));
            meta.lore(lore);
            item.setItemMeta(meta);
            w.inv.setItem(9 + p * 2, item); // sloty 11, 13, 15
        }
        gracz.openInventory(w.inv);
    }

    private void otworzEdytor(Player gracz, int poziom) {
        Widok w = new Widok(poziom);
        w.inv = Bukkit.createInventory(w, 54,
                Component.text("Drop: ", NamedTextColor.DARK_GRAY).append(Magazyn.nazwa(poziom)));
        rysuj(w);
        gracz.openInventory(w.inv);
    }

    private void rysuj(Widok w) {
        w.inv.clear();
        List<Magazyn.Wpis> drop = magazyn.drop(w.poziom);
        int suma = magazyn.sumaWag(w.poziom);
        for (int i = 0; i < drop.size(); i++) {
            Magazyn.Wpis wpis = drop.get(i);
            ItemStack item = wpis.item.clone();
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            lore.add(Component.empty());
            lore.add(Magazyn.linia(String.format(Locale.ROOT, "Szansa: %.1f%%  (waga %d)", 100.0 * wpis.waga / suma, wpis.waga),
                    NamedTextColor.YELLOW));
            lore.add(Magazyn.linia("LPM +1  |  PPM -1", NamedTextColor.GREEN));
            lore.add(Magazyn.linia("Shift+LPM +10  |  Shift+PPM -10", NamedTextColor.GREEN));
            lore.add(Magazyn.linia("Q - usu\u0144 z dropu", NamedTextColor.RED));
            meta.lore(lore);
            item.setItemMeta(meta);
            w.inv.setItem(i, item);
        }
        for (int i = 45; i < 54; i++) w.inv.setItem(i, ikona(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of()));
        w.inv.setItem(WSTECZ, ikona(Material.ARROW, Magazyn.linia("Wstecz", NamedTextColor.WHITE), List.of()));
        w.inv.setItem(WYGLAD, ikona(Material.ARMOR_STAND, Magazyn.linia("Zmie\u0144 wygl\u0105d prezentu", TextColor.color(0xC79BFF)),
                List.of("Trzymaj w r\u0119ce np. g\u0142ow\u0119 prezentu", "i kliknij tutaj.")));
        w.inv.setItem(POMOC, ikona(Material.BOOK, Magazyn.linia("Jak doda\u0107 rzecz?", NamedTextColor.GOLD),
                List.of("Kliknij przedmiot w swoim ekwipunku.", "Zostanie skopiowany do dropu (z ilo\u015bci\u0105", "i enchantami). Nie tracisz go.")));
        w.inv.setItem(WEZ, ikona(Material.LIME_DYE, Magazyn.linia("We\u017a ten prezent", NamedTextColor.GREEN), List.of()));
    }

    private static ItemStack ikona(Material material, Component nazwa, List<String> opis) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(nazwa);
        meta.lore(opis.stream().map(s -> Magazyn.linia(s, NamedTextColor.GRAY)).toList());
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Widok) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Widok w)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player gracz) || !gracz.hasPermission("prezenty.admin")) return;
        int slot = e.getRawSlot();
        ClickType klik = e.getClick();
        if (slot < 0 || klik == ClickType.DOUBLE_CLICK) return;

        if (w.poziom == 0) {
            for (int p = 1; p <= Magazyn.POZIOMY; p++) {
                if (slot != 9 + p * 2) continue;
                int poziom = p;
                if (klik.isRightClick()) magazyn.dajPrezent(gracz, p, 1);
                else if (klik.isLeftClick()) pozniej(() -> otworzEdytor(gracz, poziom));
            }
            return;
        }

        List<Magazyn.Wpis> drop = magazyn.drop(w.poziom);
        if (slot >= w.inv.getSize()) { // klik w ekwipunek gracza = dodaj kopie
            ItemStack item = e.getCurrentItem();
            if (item == null || item.getType().isAir()) return;
            if (magazyn.poziom(item) != 0) {
                PrezentyPlugin.info(gracz, "Nie mozna wlozyc prezentu do prezentu.", NamedTextColor.RED);
            } else if (drop.size() >= Magazyn.MAX_DROP) {
                PrezentyPlugin.info(gracz, "Skrzynka jest pelna (45 rzeczy).", NamedTextColor.RED);
            } else {
                drop.add(new Magazyn.Wpis(item.clone(), 10));
                zmieniono(gracz, w.poziom);
            }
        } else if (slot < drop.size()) {
            Magazyn.Wpis wpis = drop.get(slot);
            switch (klik) {
                case LEFT -> wpis.waga = Math.min(1000, wpis.waga + 1);
                case RIGHT -> wpis.waga = Math.max(1, wpis.waga - 1);
                case SHIFT_LEFT -> wpis.waga = Math.min(1000, wpis.waga + 10);
                case SHIFT_RIGHT -> wpis.waga = Math.max(1, wpis.waga - 10);
                case DROP, CONTROL_DROP -> drop.remove(slot);
                default -> {
                    return;
                }
            }
            zmieniono(gracz, w.poziom);
        } else if (slot == WSTECZ) {
            pozniej(() -> otworzMenu(gracz));
        } else if (slot == WEZ) {
            magazyn.dajPrezent(gracz, w.poziom, 1);
        } else if (slot == WYGLAD) {
            ItemStack reka = gracz.getInventory().getItemInMainHand();
            if (reka.getType().isAir() || magazyn.poziom(reka) != 0) {
                PrezentyPlugin.info(gracz, "Trzymaj w rece przedmiot, ktory ma byc wygladem.", NamedTextColor.RED);
                return;
            }
            magazyn.ustawWyglad(w.poziom, reka);
            PrezentyPlugin.info(gracz, "Zmieniono wyglad prezentu " + w.poziom + ".", NamedTextColor.GREEN);
        }
    }

    /** Zapis i odswiezenie u wszystkich, ktorzy edytuja ten poziom. */
    private void zmieniono(Player kto, int poziom) {
        magazyn.zapisz();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Widok w && w.poziom == poziom) rysuj(w);
        }
        kto.playSound(kto.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
    }

    private void pozniej(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }
}
