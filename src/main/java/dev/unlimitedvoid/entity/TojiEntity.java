package dev.unlimitedvoid.entity;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.item.CursedToolItem;
import dev.unlimitedvoid.server.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.Comparator;

/** Physical fighter. No inherited Sukuna abilities, regeneration or domain casting. */
public final class TojiEntity extends PathfinderMob {
    private static final EntityDataAccessor<Long> ATTACK=SynchedEntityData.defineId(TojiEntity.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> STEP=SynchedEntityData.defineId(TojiEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DRAW=SynchedEntityData.defineId(TojiEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FACING=SynchedEntityData.defineId(TojiEntity.class,EntityDataSerializers.FLOAT);
    private final net.minecraft.world.SimpleContainer vault=new net.minecraft.world.SimpleContainer(9){
        @Override public boolean canPlaceItem(int slot,ItemStack item){return item.getItem() instanceof CursedToolItem;}
        @Override public boolean stillValid(net.minecraft.world.entity.player.Player player){return TojiEntity.this.isAlive()&&player.distanceToSqr(TojiEntity.this)<=64;}
    };
    private boolean vaultInitialized;
    private float combatYaw=Float.NaN;
    private int cooldown,weaponCooldown,pending=-1,dodgeCooldown;
    public TojiEntity(EntityType<? extends TojiEntity> type,Level level){super(type,level);setPersistenceRequired();setMaxUpStep(1);}
    public static AttributeSupplier attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,850).add(Attributes.MOVEMENT_SPEED,.42).add(Attributes.ATTACK_DAMAGE,32).add(Attributes.FOLLOW_RANGE,36).add(Attributes.KNOCKBACK_RESISTANCE,.65).build();}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(ATTACK,-100L);entityData.define(STEP,0);entityData.define(DRAW,0);entityData.define(FACING,Float.NaN);}
    @Override protected void registerGoals(){goalSelector.addGoal(0,new NpcOrderGoal(this));goalSelector.addGoal(1,new FloatGoal(this));goalSelector.addGoal(8,new RandomStrollGoal(this,.7));goalSelector.addGoal(9,new RandomLookAroundGoal(this));}
    public boolean rampaging(){return getType()==DomainEntities.RAMPAGING_TOJI.get();}
    public float attackAge(float partial){return level().getGameTime()-entityData.get(ATTACK)+partial;}
    public int combo(){return entityData.get(STEP);}
    public boolean drawing(){return entityData.get(DRAW)>0;}
    public String status(){return drawing()?"咒灵武器库 · 拔刀":attackAge(0)<18?"持械连招 · "+(combo()+1):rampaging()?"暴走 · 游云":"天与咒缚 · 警戒";}
    public void cancelAttack(){entityData.set(FACING,Float.NaN);entityData.set(ATTACK,-100L);entityData.set(DRAW,0);pending=-1;cooldown=10;}
    public boolean enemy(LivingEntity target){
        if(!NpcControlService.canFight(this)||target==this||!target.isAlive()||isAlliedTo(target))return false;
        if(NpcControlService.supported(target)){Boolean team=NpcControlService.teamEnemy(this,target);if(team!=null)return team;}
        return target instanceof Enemy||target instanceof JujutsuNpc||target instanceof MahoragaEntity;
    }
    public void acquireTarget(){var candidates=level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(32),e->enemy(e)&&hasLineOfSight(e));candidates.stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(this::setTarget);}
    public net.minecraft.world.SimpleContainer vault(){initializeVault();return vault;}
    public int storedWeapons(){initializeVault();int n=0;for(int i=0;i<vault.getContainerSize();i++)if(!vault.getItem(i).isEmpty())n++;return n;}
    private void initializeVault(){
        if(vaultInitialized)return;vaultInitialized=true;
        for(int kind=0;kind<3;kind++)if(!rampaging()||kind==2){var stack=new ItemStack(kind==0?DomainItems.INVERTED_SPEAR.get():kind==1?DomainItems.SPLIT_SOUL_KATANA.get():DomainItems.PLAYFUL_CLOUD.get());if(!getMainHandItem().is(stack.getItem()))vault.setItem(kind,stack);}
    }
    private static int weaponKind(ItemStack item){return item.is(DomainItems.INVERTED_SPEAR.get())?0:item.is(DomainItems.SPLIT_SOUL_KATANA.get())?1:item.is(DomainItems.PLAYFUL_CLOUD.get())?2:3;}
    private int storedSlot(int kind){for(int i=0;i<vault.getContainerSize();i++)if(!vault.getItem(i).isEmpty()&&weaponKind(vault.getItem(i))==kind)return i;return -1;}
    private int weapon(){return weaponKind(getMainHandItem());}
    public void equipWeapon(int kind){
        initializeVault();
        if(weapon()!=kind){int slot=storedSlot(kind);if(slot<0)return;var next=vault.removeItemNoUpdate(slot);vault.setItem(slot,getMainHandItem());setItemSlot(EquipmentSlot.MAINHAND,next);}
        if(kind==2&&rampaging()&&getHealth()<getMaxHealth()*.5)getMainHandItem().getOrCreateTag().putInt("uv_cloud_form",2);
        setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);setDropChance(EquipmentSlot.MAINHAND,0);
    }
    /** Called at the authored contact frame only; failed/blocked strikes cannot apply tool effects. */
    public boolean strike(LivingEntity target){
        if(!enemy(target)||!facingTarget(target,55)||distanceToSqr(target)>reach()*reach()||!hasLineOfSight(target))return false;
        var stack=getMainHandItem();if(!(stack.getItem() instanceof CursedToolItem tool))return target.hurt(damageSources().mobAttack(this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE));
        DamageSource source=damageSources().mobAttack(this);
        if(tool.kind==CursedToolItem.Kind.SOUL)source=new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CursedToolCombat.SOUL_CUT),this);
        float damage=(float)getAttributeValue(Attributes.ATTACK_DAMAGE)*(rampaging()?1.2f:1)*(combo()==2?1.35f:1);
        if(!target.hurt(source,damage))return false;
        CursedToolCombat.landed(tool,stack,this,target);doEnchantDamageEffects(this,target);return true;
    }
    private float targetYaw(LivingEntity target){return (float)(net.minecraft.util.Mth.atan2(target.getZ()-getZ(),target.getX()-getX())*180/Math.PI)-90;}
    public boolean facingTarget(LivingEntity target,float tolerance){return Math.abs(net.minecraft.util.Mth.wrapDegrees(targetYaw(target)-getYRot()))<=tolerance;}
    @Override public void tick(){
        super.tick();float desired=entityData.get(FACING);
        if(!Float.isFinite(desired)||isNoAi()||!isAlive()){combatYaw=Float.NaN;return;}
        // Apply after vanilla movement/body controllers, on both server and observing clients.
        if(!Float.isFinite(combatYaw))combatYaw=getYRot();
        combatYaw=net.minecraft.util.Mth.approachDegrees(combatYaw,desired,35);
        setYRot(combatYaw);setYBodyRot(combatYaw);setYHeadRot(combatYaw);
    }
    private double reach(){return weapon()==2?3.5:2.9;}
    @Override public void aiStep(){
        super.aiStep();if(level().isClientSide||isNoAi()||!isAlive())return;
        if(getMainHandItem().isEmpty())equipWeapon(rampaging()?2:0);
        if(CombatArtsService.hitStopped(this))return;
        if(!NpcControlService.canFight(this)||DomainService.isCaptive(getUUID())){cancelAttack();getNavigation().stop();return;}
        cooldown--;weaponCooldown--;dodgeCooldown--;
        if(getTarget()==null||!enemy(getTarget())||distanceToSqr(getTarget())>40*40){setTarget(null);cancelAttack();if(tickCount%15==0)acquireTarget();}
        var target=getTarget();if(target==null)return;
        entityData.set(FACING,targetYaw(target));getLookControl().setLookAt(target,40,40);
        if(drawing()){getNavigation().stop();int left=entityData.get(DRAW)-1;entityData.set(DRAW,left);if(left==0){equipWeapon(pending);pending=-1;weaponCooldown=65;}return;}
        float age=attackAge(0);
        if(age<18){getNavigation().stop();if(age==7)strike(target);return;}
        int desired=rampaging()?2:target instanceof JujutsuNpc g&&g.isGojo()?0:target.getArmorValue()>5?1:2;
        if(weaponCooldown<=0&&desired!=weapon()&&storedSlot(desired)>=0){pending=desired;entityData.set(DRAW,12);return;}
        if(rampaging()&&getHealth()<getMaxHealth()*.5&&CursedToolItem.cloudForm(getMainHandItem())!=2)equipWeapon(2);
        double distance=distanceToSqr(target);
        if(dodgeCooldown<=0&&distance<36&&getHealth()<getMaxHealth()*.8&&onGround()&&hasLineOfSight(target)){
            var toward=target.position().subtract(position()).multiply(1,0,1).normalize();double side=random.nextBoolean()?1:-1;
            var step=new net.minecraft.world.phys.Vec3(-toward.z*side*.65,0,toward.x*side*.65);
            if(level().noCollision(this,getBoundingBox().move(step))&&!level().isEmptyBlock(blockPosition().offset((int)Math.signum(step.x),-1,(int)Math.signum(step.z))))setDeltaMovement(getDeltaMovement().add(step));
            dodgeCooldown=45;
        }
        if(distance>reach()*reach()||!hasLineOfSight(target)){if(tickCount%5==0)getNavigation().moveTo(target,1.25);return;}
        getNavigation().stop();if(cooldown<=0&&facingTarget(target,25)){entityData.set(STEP,(combo()+1)%3);entityData.set(ATTACK,level().getGameTime());cooldown=rampaging()?20:24;}
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putInt("TojiCombo",combo());initializeVault();var list=new net.minecraft.nbt.ListTag();for(int i=0;i<vault.getContainerSize();i++)if(!vault.getItem(i).isEmpty()){var item=vault.getItem(i).save(new CompoundTag());item.putByte("Slot",(byte)i);list.add(item);}tag.put("TojiVault",list);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);vault.clearContent();vaultInitialized=tag.contains("TojiVault",9);if(vaultInitialized)for(var raw:tag.getList("TojiVault",10)){var item=(CompoundTag)raw;int slot=item.getByte("Slot")&255;if(slot<9)vault.setItem(slot,ItemStack.of(item));}entityData.set(STEP,Math.floorMod(tag.getInt("TojiCombo"),3));cancelAttack();}
    @Override public boolean removeWhenFarAway(double distance){return false;}
}
