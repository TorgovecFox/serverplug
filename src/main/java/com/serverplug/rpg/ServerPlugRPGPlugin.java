package com.serverplug.rpg;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class ServerPlugRPGPlugin extends JavaPlugin implements Listener, TabExecutor {
    private ProfileManager profiles;

    @Override
    public void onEnable() {
        profiles = new ProfileManager(this);
        profiles.load();
        Objects.requireNonNull(getCommand("rpg")).setExecutor(this);
        Objects.requireNonNull(getCommand("rpg")).setTabCompleter(this);
        getServer().getPluginManager().registerEvents(this, this);
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) applyPassivesTick(p);
            }
        }.runTaskTimer(this, 20L, 20L);
    }

    @Override
    public void onDisable() {
        profiles.save();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        PlayerProfile pp = profiles.get(event.getPlayer().getUniqueId());
        if (pp.baseClass == null) {
            event.getPlayer().sendMessage(ChatColor.GOLD + "Выберите стартовый класс: /rpg class <страж|рубака|послушник|охотник|подмастерье>");
        }
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        PlayerProfile pp = profiles.get(killer.getUniqueId());
        int gain = event.getEntity() instanceof Monster ? 25 : 10;
        boolean lvl = profiles.addXp(pp, gain);
        killer.sendActionBar(ChatColor.AQUA + "+" + gain + " XP");
        if (lvl) killer.sendMessage(ChatColor.GREEN + "Новый уровень: " + pp.level);
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;
        PlayerProfile pp = profiles.get(attacker.getUniqueId());
        if (pp.baseClass == BaseClass.GUARDIAN && attacker.getInventory().getItemInOffHand().getType() == Material.SHIELD) {
            event.setDamage(event.getDamage() * 0.9);
        }
        if (pp.specialization == Specialization.KNIGHT_CONQUEROR && attacker.getNoDamageTicks() == 0) {
            // every third hit ignites
            int ticks = attacker.getStatistic(org.bukkit.Statistic.DAMAGE_DEALT) % 3 == 0 ? 80 : 0;
            if (ticks > 0 && event.getEntity() instanceof LivingEntity living) living.setFireTicks(Math.max(living.getFireTicks(), ticks));
        }
        if (pp.specialization == Specialization.PYROMANCER && event.getEntity() instanceof LivingEntity living && pp.hasUnlockedTier(1)) {
            living.setFireTicks(Math.max(living.getFireTicks(), 60));
        }
        if (pp.specialization == Specialization.ICE_MAGE && event.getEntity() instanceof LivingEntity living && pp.hasUnlockedTier(1)) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 0));
        }
        if (pp.specialization == Specialization.EXECUTIONER && pp.hasUnlockedTier(1) && event.isCritical()) {
            if (event.getEntity() instanceof LivingEntity living) {
                living.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
                living.sendMessage(ChatColor.DARK_RED + "Мучительная рана: лечение снижено!");
            }
        }
    }

    @EventHandler
    public void onDefend(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player defender)) return;
        PlayerProfile pp = profiles.get(defender.getUniqueId());

        if (pp.baseClass == BaseClass.GUARDIAN && defender.isBlocking()) {
            event.setDamage(event.getDamage() * 0.4);
        }
        if (pp.specialization == Specialization.KNIGHT_STALKER && defender.isBlocking()) {
            event.setDamage(event.getDamage() * 0.1);
        }
        if (pp.specialization == Specialization.KNIGHT_STALKER && pp.hasUnlockedTier(1)) {
            long nearby = defender.getNearbyEntities(8, 8, 8).stream().filter(e -> e instanceof Monster).count();
            if (nearby >= 3) event.setDamage(event.getDamage() * 0.8);
        }
        if (pp.specialization == Specialization.KNIGHT_CONQUEROR && pp.hasUnlockedTier(1) && event.getDamager() instanceof LivingEntity living) {
            living.setFireTicks(Math.max(living.getFireTicks(), 40));
        }
        if (pp.specialization == Specialization.ICE_MAGE && pp.hasUnlockedTier(3) && event.getDamager() instanceof LivingEntity living) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player p = event.getPlayer();
        PlayerProfile pp = profiles.get(p.getUniqueId());
        if (pp.specialization == Specialization.BERSERKER && System.currentTimeMillis() < pp.berserkModeUntil) {
            Vector direction = p.getLocation().getDirection().setY(0).normalize();
            p.setVelocity(direction.multiply(0.55));
        }
        if (pp.specialization == Specialization.RANGER && pp.hasUnlockedTier(1)) {
            if (p.getVelocity().lengthSquared() < 0.0008) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, false, false, true));
            }
        }
    }

    private void applyPassivesTick(Player p) {
        PlayerProfile pp = profiles.get(p.getUniqueId());
        if (pp.baseClass == null) return;

        if (pp.specialization == Specialization.BERSERKER && pp.hasUnlockedTier(1)) {
            double missing = 1.0 - (p.getHealth() / Objects.requireNonNull(p.getAttribute(Attribute.MAX_HEALTH)).getValue());
            int stage = (int) (missing / 0.2);
            p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 40, Math.max(0, stage - 1), false, false, true));
        }
        if (pp.specialization == Specialization.EXECUTIONER && pp.hasUnlockedTier(3)) {
            boolean bleedingNearby = p.getNearbyEntities(8,8,8).stream().filter(e -> e instanceof LivingEntity le && le.getFireTicks() > 0).count() > 0;
            if (bleedingNearby) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, false, false, true));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        PlayerProfile pp = profiles.get(p.getUniqueId());
        if (args.length == 0) {
            p.sendMessage(ChatColor.YELLOW + "/rpg class <класс>, /rpg spec <ветка>, /rpg cast <навык>, /rpg info");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "class" -> {
                if (args.length < 2) return true;
                if (pp.baseClass != null) {
                    p.sendMessage(ChatColor.RED + "Класс уже выбран.");
                    return true;
                }
                BaseClass bc = BaseClass.fromInput(args[1]);
                if (bc == null) return true;
                pp.baseClass = bc;
                equipClass(p, bc);
                p.sendMessage(ChatColor.GREEN + "Вы выбрали класс: " + bc.display);
            }
            case "spec" -> {
                if (args.length < 2 || pp.level < 10 || pp.baseClass == null) {
                    p.sendMessage(ChatColor.RED + "Специализация доступна на 10 уровне.");
                    return true;
                }
                if (pp.specialization != null) {
                    p.sendMessage(ChatColor.RED + "Специализация уже выбрана.");
                    return true;
                }
                Specialization spec = Specialization.fromInput(args[1]);
                if (spec == null || spec.root != pp.baseClass) {
                    p.sendMessage(ChatColor.RED + "Некорректная специализация для вашего класса.");
                    return true;
                }
                pp.specialization = spec;
                p.sendMessage(ChatColor.LIGHT_PURPLE + "Вы выбрали специализацию: " + spec.display);
            }
            case "cast" -> {
                if (args.length < 2) return true;
                castAbility(p, pp, args[1].toLowerCase(Locale.ROOT));
            }
            case "info" -> {
                p.sendMessage(ChatColor.GOLD + "Класс: " + (pp.baseClass == null ? "-" : pp.baseClass.display));
                p.sendMessage(ChatColor.GOLD + "Спек: " + (pp.specialization == null ? "-" : pp.specialization.display));
                p.sendMessage(ChatColor.GOLD + "Ур.: " + pp.level + " XP: " + pp.xp + "/" + profiles.xpToNext(pp.level));
                p.sendMessage(ChatColor.GOLD + "Тир спека: " + pp.specializationTier() + " (11/15/20/25)");
            }
            case "xp" -> {
                if (!p.hasPermission("serverplug.admin") || args.length < 3) return true;
                Player t = Bukkit.getPlayer(args[1]);
                if (t == null) return true;
                int n = Integer.parseInt(args[2]);
                profiles.addXp(profiles.get(t.getUniqueId()), n);
            }
        }
        return true;
    }

    private void equipClass(Player p, BaseClass bc) {
        p.getInventory().clear();
        p.getInventory().addItem(new ItemStack(bc.primary));
        if (bc.offhand != null) p.getInventory().setItemInOffHand(new ItemStack(bc.offhand));
    }

    private void castAbility(Player p, PlayerProfile pp, String ability) {
        if (pp.baseClass == null) return;
        switch (ability) {
            case "вызов" -> taunt(p, 8, 80);
            case "стойкость" -> { p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1)); }
            case "удар-щитом" -> nearbyEnemies(p,3).forEach(e->{e.damage(4,p);e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,20,10));});
            case "рывок" -> dash(p, 1.3, 6);
            case "кровотечение" -> p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, 0));
            case "малая-вспышка" -> p.getWorld().getNearbyPlayers(p.getLocation(), 8).forEach(t -> t.setHealth(Math.min(t.getHealth()+6, Objects.requireNonNull(t.getAttribute(Attribute.MAX_HEALTH)).getValue())));
            case "очищение" -> p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            case "символ-веры" -> {
                Location loc = p.getLocation();
                new BukkitRunnable(){int life=8;@Override public void run(){if(life--<=0){cancel();return;} p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc, 25, 1.5, 0.2, 1.5, 0); p.getWorld().getNearbyPlayers(loc, 3).forEach(a -> a.setHealth(Math.min(a.getHealth()+2, Objects.requireNonNull(a.getAttribute(Attribute.MAX_HEALTH)).getValue())));} }.runTaskTimer(this,0,20);
            }
            case "меткий-выстрел" -> p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 60, 1));
            case "ловушка" -> p.getLocation().getBlock().setType(Material.COBWEB);
            case "ледяная-стрела" -> nearbyEnemies(p, 14).stream().findFirst().ifPresent(e -> e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1)));
            case "искра" -> nearbyEnemies(p,3).forEach(e -> e.damage(6,p));
            case "провокационный-крик" -> { if (pp.hasUnlockedTier(2)) taunt(p, 10, 80); }
            case "небесный-доспех" -> { if (pp.hasUnlockedTier(4)) p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 4)); }
            case "стена" -> { if (pp.specialization==Specialization.KNIGHT_STALKER) p.getLocation().getBlock().setType(Material.IRON_BLOCK); }
            case "огненный-рывок" -> { if (pp.hasUnlockedTier(2)) {dash(p,1.4,8); p.getWorld().spawnParticle(Particle.FLAME,p.getLocation(),60,1,0.2,1,0.05);} }
            case "казнь" -> nearbyEnemies(p,4).forEach(e->{ if(e.getHealth()/Objects.requireNonNull(e.getAttribute(Attribute.MAX_HEALTH)).getValue()<0.2) e.damage(20,p);} );
            case "стойкость-берсерка" -> { if (pp.hasUnlockedTier(4)) {p.setHealth(Math.min(p.getHealth()+6, Objects.requireNonNull(p.getAttribute(Attribute.MAX_HEALTH)).getValue())); p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1)); }}
            case "вихрь" -> { if(pp.hasUnlockedTier(2)) new BukkitRunnable(){int t=8;@Override public void run(){if(t--<=0){cancel();return;} nearbyEnemies(p,4).forEach(e->e.damage(3,p));}}.runTaskTimer(this,0,5); }
            case "режим-берсерка" -> { if (pp.hasUnlockedTier(4)) {pp.berserkModeUntil=System.currentTimeMillis()+6000;p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH,120,2));}}
            case "отравленные-лезвия" -> { if (pp.hasUnlockedTier(2)) p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0)); }
            case "повешение" -> { if (pp.hasUnlockedTier(4)) nearbyEnemies(p,2).stream().findFirst().ifPresent(e->{e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,60,10));e.damage(10,p);}); }
            case "цветок-жизни" -> { if (pp.hasUnlockedTier(2)) summonHealingTotem(p.getLocation(), 12); }
            case "омоложение" -> { if (pp.hasUnlockedTier(3)) p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1)); }
            case "лесной-дух" -> { if (pp.hasUnlockedTier(4)) {Wolf wolf=(Wolf)p.getWorld().spawnEntity(p.getLocation(),EntityType.WOLF);wolf.setOwner(p);} }
            case "божественный-щит" -> { if (pp.hasUnlockedTier(1)) p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 120, 2)); }
            case "благословение-мощи" -> { if (pp.hasUnlockedTier(2)) p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 160, 0)); }
            case "благословение-скорости" -> { if (pp.hasUnlockedTier(3)) {p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 1));p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE,160,1));} }
            case "светоч" -> { if (pp.hasUnlockedTier(4)) p.getWorld().getNearbyPlayers(p.getLocation(),10).forEach(a->a.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,60,4))); }
            case "пробивной-выстрел" -> { if (pp.hasUnlockedTier(2)) nearbyEnemies(p,20).forEach(e->e.damage(8,p)); }
            case "метка-смерти" -> { if (pp.hasUnlockedTier(3)) p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 60, 2)); }
            case "разрывной-выстрел" -> { if (pp.hasUnlockedTier(4)) p.getWorld().createExplosion(p.getLocation().add(p.getLocation().getDirection().multiply(5)),2.5f,false,false,p); }
            case "капкан" -> { if (pp.hasUnlockedTier(2)) p.getLocation().getBlock().setType(Material.POWDER_SNOW); }
            case "верный-друг" -> { if (pp.hasUnlockedTier(3)) {Wolf wolf=(Wolf)p.getWorld().spawnEntity(p.getLocation(),EntityType.WOLF);wolf.setOwner(p);} }
            case "охотничьи-угодья" -> { if (pp.hasUnlockedTier(4)) p.getWorld().getNearbyPlayers(p.getLocation(),8).forEach(a->a.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,100,0))); }
            case "огненный-шар" -> { if (pp.hasUnlockedTier(2)) p.launchProjectile(Fireball.class); }
            case "огненный-щит" -> { if (pp.hasUnlockedTier(3)) p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE,200,0)); }
            case "метеорит" -> { if (pp.hasUnlockedTier(4)) p.getWorld().createExplosion(p.getTargetBlockExact(30).getLocation(), 5f, true, true, p); }
            case "ледяная-глыба" -> { if (pp.hasUnlockedTier(2)) nearbyEnemies(p,10).stream().findFirst().ifPresent(e -> {e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,60,10));e.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,60,2));}); }
            case "снежная-буря" -> { if (pp.hasUnlockedTier(4)) new BukkitRunnable(){int t=6;@Override public void run(){if(t--<=0){cancel();return;} nearbyEnemies(p,6).forEach(e->{e.damage(2,p);e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,40,2));});}}.runTaskTimer(this,0,20); }
            default -> p.sendMessage(ChatColor.RED + "Неизвестная способность: " + ability);
        }
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.2f);
    }

    private void summonHealingTotem(Location location, int ticks) {
        ArmorStand stand = (ArmorStand) location.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setMarker(true);
        new BukkitRunnable(){int life=ticks;@Override public void run(){if(life--<=0||stand.isDead()){stand.remove();cancel();return;} stand.getWorld().spawnParticle(Particle.HEART, stand.getLocation(), 8, 1, 0.5, 1, 0); stand.getWorld().getNearbyPlayers(stand.getLocation(),4).forEach(a->a.setHealth(Math.min(a.getHealth()+1.5, Objects.requireNonNull(a.getAttribute(Attribute.MAX_HEALTH)).getValue())));} }.runTaskTimer(this,0,60);
    }

    private void dash(Player p, double power, double damage) {
        p.setVelocity(p.getLocation().getDirection().multiply(power));
        Bukkit.getScheduler().runTaskLater(this, () -> nearbyEnemies(p, 2.5).forEach(e -> e.damage(damage, p)), 8L);
    }

    private void taunt(Player p, double radius, int ticks) {
        p.getWorld().getNearbyEntities(p.getLocation(), radius, radius, radius).stream()
                .filter(Mob.class::isInstance)
                .map(Mob.class::cast)
                .forEach(mob -> mob.setTarget(p));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, 0));
    }

    private List<LivingEntity> nearbyEnemies(Player p, double radius) {
        List<LivingEntity> enemies = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            if (e instanceof Monster m) enemies.add(m);
        }
        return enemies;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("class", "spec", "cast", "info", "xp");
        return Collections.emptyList();
    }
}
