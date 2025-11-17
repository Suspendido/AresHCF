package me.keano.azurite.modules.balloons.spawner;

import me.keano.azurite.modules.balloons.Balloon;
import me.keano.azurite.modules.balloons.BalloonContext;
import me.keano.azurite.modules.balloons.BalloonManager;
import net.minecraft.server.v1_8_R3.Entity;
import net.minecraft.server.v1_8_R3.EntityArmorStand;
import net.minecraft.server.v1_8_R3.PacketPlayOutAttachEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityEquipment;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityTeleport;
import net.minecraft.server.v1_8_R3.PacketPlayOutSpawnEntityLiving;
import net.minecraft.server.v1_8_R3.PacketPlayOutWorldParticles;
import net.minecraft.server.v1_8_R3.WorldServer;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class BalloonSpawner {

    private static final double STATIONARY_DISTANCE_SQUARED = 0.0025D;
    private static final double STATIONARY_VELOCITY_SQUARED = 0.0036D;
    private static final int STATIONARY_TICKS_THRESHOLD = 40;
    private static final int AFK_ANIMATION_DURATION = 160;

    private final BalloonManager manager;

    public BalloonSpawner(BalloonManager manager) {
        this.manager = manager;
    }

    public BalloonContext spawn(Player player, Balloon balloon) {
        WorldServer world = ((CraftWorld) player.getWorld()).getHandle();
        Location eye = player.getEyeLocation();

        double x = eye.getX();
        double y = eye.getY() + 1.05D;
        double z = eye.getZ();

        EntityArmorStand anchor = new EntityArmorStand(world);
        anchor.setLocation(x, y, z, eye.getYaw(), 0.0F);
        anchor.setInvisible(true);
        anchor.setSmall(true);
        anchor.setGravity(false);
        anchor.setBasePlate(false);
        anchor.noclip = true;

        EntityArmorStand display = new EntityArmorStand(world);
        display.setLocation(x, y, z, eye.getYaw(), 0.0F);
        display.setInvisible(true);
        display.setSmall(true);
        display.setGravity(false);
        display.setBasePlate(false);
        display.noclip = true;

        BalloonContext ctx = new BalloonContext(player.getUniqueId(), balloon, anchor, display);
        ctx.setPosition(x, y, z);
        ctx.setVelocity(0.0D, 0.0D, 0.0D);
        ctx.setLastAttachTick(0L);
        Location base = player.getLocation();
        ctx.setLastPlayerPosition(base.getX(), base.getY(), base.getZ());
        ctx.resetAfkState();

        broadcast(anchor, new PacketPlayOutSpawnEntityLiving(anchor));
        broadcast(display, new PacketPlayOutSpawnEntityLiving(display));

        broadcast(display, new PacketPlayOutEntityEquipment(
                display.getId(),
                4,
                CraftItemStack.asNMSCopy(manager.createBalloonHelmet(balloon))
        ));

        broadcast(anchor, new PacketPlayOutAttachEntity(1, anchor, ((CraftPlayer) player).getHandle()));
        return ctx;
    }

    public void update(Player player, BalloonContext ctx) {
        ctx.tickAge();

        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        if (Double.isNaN(direction.lengthSquared()) || direction.lengthSquared() == 0) {
            direction = new Vector(0, 0, 1);
        }
        direction.normalize();

        Vector right = new Vector(-direction.getZ(), 0, direction.getX());
        if (right.lengthSquared() == 0) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();

        Location base = player.getLocation();
        double dx = base.getX() - ctx.getLastPlayerX();
        double dy = base.getY() - ctx.getLastPlayerY();
        double dz = base.getZ() - ctx.getLastPlayerZ();
        double distanceSquared = dx * dx + dy * dy + dz * dz;

        boolean stationary = distanceSquared < STATIONARY_DISTANCE_SQUARED
                && player.getVelocity().lengthSquared() < STATIONARY_VELOCITY_SQUARED;

        if (stationary) {
            ctx.incrementStationaryTicks();
            if (ctx.getStationaryTicks() < STATIONARY_TICKS_THRESHOLD) {
                ctx.setAfkAnimation(-1);
            } else if (ctx.getAfkAnimation() == -1) {
                ctx.setAfkAnimation(0);
                ctx.markAnimationSwitch(ctx.getAge());
            } else if (ctx.getAge() - ctx.getLastAnimationSwitchTick() >= AFK_ANIMATION_DURATION) {
                int next = (ctx.getAfkAnimation() + 1) % 3;
                ctx.setAfkAnimation(next);
                ctx.markAnimationSwitch(ctx.getAge());
            }
        } else {
            ctx.resetAfkState();
        }

        ctx.setLastPlayerPosition(base.getX(), base.getY(), base.getZ());

        double bob = Math.sin(ctx.getAge() / 6.0D) * 0.18D;
        double sway = Math.sin(ctx.getAge() / 12.0D) * 0.24D;

        Vector offset = direction.clone().multiply(-0.65D)
                .add(new Vector(0, 1.05D + bob, 0))
                .add(right.clone().multiply(sway));

        boolean useAfkAnimation = stationary
                && ctx.getStationaryTicks() >= STATIONARY_TICKS_THRESHOLD
                && ctx.getAfkAnimation() >= 0;

        if (useAfkAnimation) {
            switch (ctx.getAfkAnimation()) {
                case 0: {
                    double wave = Math.sin(ctx.getAge() / 5.0D) * 0.35D;
                    double twist = Math.sin(ctx.getAge() / 9.0D) * 0.25D;
                    offset.add(right.clone().multiply(wave));
                    offset.add(direction.clone().multiply(twist));
                    break;
                }
                case 1: {
                    double bounce = Math.sin(ctx.getAge() / 3.0D) * 0.4D;
                    double settle = Math.cos(ctx.getAge() / 6.0D) * 0.1D;
                    offset.add(new Vector(0, bounce, 0));
                    offset.add(direction.clone().multiply(settle));
                    break;
                }
                case 2: {
                    double angle = ctx.getAge() / 6.0D;
                    double radius = 0.35D;
                    Vector orbitRight = right.clone().multiply(Math.cos(angle) * radius);
                    Vector orbitForward = direction.clone().multiply(Math.sin(angle) * radius);
                    offset.add(orbitRight).add(orbitForward);
                    break;
                }
                default:
                    break;
            }
        }

        Vector target = eye.toVector().add(offset);

        double k = 0.35D;
        double damping = 0.18D;

        double ax = (target.getX() - ctx.getPx()) * k - ctx.getVx() * damping;
        double ay = (target.getY() - ctx.getPy()) * k - ctx.getVy() * damping;
        double az = (target.getZ() - ctx.getPz()) * k - ctx.getVz() * damping;

        ctx.addVelocity(ax, ay, az);
        ctx.addPosition(ctx.getVx(), ctx.getVy(), ctx.getVz());

        float yaw = eye.getYaw();
        ctx.getAnchor().setLocation(ctx.getPx(), ctx.getPy(), ctx.getPz(), yaw, 0.0F);
        ctx.getDisplay().setLocation(ctx.getPx(), ctx.getPy(), ctx.getPz(), yaw, 0.0F);

        broadcast(ctx.getAnchor(), new PacketPlayOutEntityTeleport(ctx.getAnchor()));
        broadcast(ctx.getDisplay(), new PacketPlayOutEntityTeleport(ctx.getDisplay()));

        double speed = Math.sqrt(ctx.getVx() * ctx.getVx() + ctx.getVy() * ctx.getVy() + ctx.getVz() * ctx.getVz());
        if (ctx.getBalloon().getParticles().isEnabled() && speed > 0.01D && ctx.getAge() % 4 == 0) {
            Balloon.Particles particles = ctx.getBalloon().getParticles();
            PacketPlayOutWorldParticles packet = new PacketPlayOutWorldParticles(
                    particles.getType(),
                    true,
                    (float) (ctx.getPx() - ctx.getVx() * 2.0D),
                    (float) (ctx.getPy() - 0.1D),
                    (float) (ctx.getPz() - ctx.getVz() * 2.0D),
                    particles.getRed(),
                    particles.getGreen(),
                    particles.getBlue(),
                    particles.getSize(),
                    0,
                    new int[0]
            );
            broadcast(ctx.getAnchor(), packet);
        }

        if (ctx.getAge() % 40 == 0) {
            ctx.setLastAttachTick(ctx.getAge());
            broadcast(ctx.getAnchor(), new PacketPlayOutAttachEntity(1, ctx.getAnchor(), ((CraftPlayer) player).getHandle()));
        }
    }

    public void destroy(BalloonContext ctx) {
        broadcast(ctx.getAnchor(), new PacketPlayOutAttachEntity(1, ctx.getAnchor(), null));
        broadcast(ctx.getAnchor(), new PacketPlayOutEntityDestroy(ctx.getAnchor().getId(), ctx.getDisplay().getId()));
    }

    public void showTo(Player viewer, BalloonContext ctx) {
        if (viewer == null || !viewer.isOnline()) return;

        Player owner = manager.getInstance().getServer().getPlayer(ctx.getOwner());
        if (owner == null || !owner.isOnline() || owner.isDead()) return;
        if (!viewer.getWorld().equals(owner.getWorld())) return;

        send(viewer, new PacketPlayOutSpawnEntityLiving(ctx.getAnchor()));
        send(viewer, new PacketPlayOutSpawnEntityLiving(ctx.getDisplay()));
        send(viewer, new PacketPlayOutEntityEquipment(
                ctx.getDisplay().getId(),
                4,
                CraftItemStack.asNMSCopy(manager.createBalloonHelmet(ctx.getBalloon()))
        ));
        send(viewer, new PacketPlayOutAttachEntity(1, ctx.getAnchor(), ((CraftPlayer) owner).getHandle()));
        send(viewer, new PacketPlayOutEntityTeleport(ctx.getAnchor()));
        send(viewer, new PacketPlayOutEntityTeleport(ctx.getDisplay()));
    }

    private void broadcast(Entity entity, net.minecraft.server.v1_8_R3.Packet<?> packet) {
        if (entity == null || packet == null) return;
        WorldServer world = (WorldServer) entity.world;
        manager.getInstance().getServer().getOnlinePlayers().stream()
                .filter(p -> p != null && p.isOnline())
                .filter(p -> ((CraftWorld) p.getWorld()).getHandle() == world)
                .forEach(p -> send(p, packet));
    }

    private void send(Player player, net.minecraft.server.v1_8_R3.Packet<?> packet) {
        if (player == null || !player.isOnline() || packet == null) return;
        ((CraftPlayer) player).getHandle().playerConnection.sendPacket(packet);
    }
}


