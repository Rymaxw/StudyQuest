package com.studyquest.battle;

import java.util.List;
import java.util.Objects;
import com.studyquest.character.Character;
import com.studyquest.item.Item;
import com.studyquest.quest.Reward;

public final class BattleEngine {
    public static final int MP_REGEN_PER_TURN = 5;
    public static final double DEFEND_DAMAGE_REDUCTION = 0.5;

    private Character player;
    private Monster monster;
    private BattleState state;
    private BattleLog log;
    private BattleResult result;
    private boolean defending;

    public void start(Character player, Monster monster) {
        Objects.requireNonNull(player, "Karakter wajib diisi.");
        Objects.requireNonNull(monster, "Monster wajib diisi.");
        if (player.getHp() <= 0) {
            throw new IllegalStateException("Karakter harus memiliki HP untuk bertarung.");
        }
        if (monster.getHp() <= 0) {
            throw new IllegalStateException("Monster sudah kalah sebelum bertarung.");
        }
        this.player = player;
        this.monster = monster;
        this.log = new BattleLog();
        this.result = null;
        this.defending = false;
        this.state = BattleState.PLAYER_TURN;
        log.add("Pertarungan dimulai: " + player.getName() + " melawan " + monster.getName() + ".");
    }

    public void playerAction(BattleAction action, int param) {
        requirePlayerTurn();
        Objects.requireNonNull(action, "Aksi wajib diisi.");

        switch (action) {
            case ATTACK -> {
                int damage = player.basicAttack(monster);
                log.add(player.getName() + " menyerang " + monster.getName() + " (" + damage + " damage).");
            }
            case SKILL -> {
                int damage = player.useSkill(param, monster);
                log.add(player.getName() + " memakai skill dan menimbulkan " + damage + " damage.");
            }
            case USE_ITEM -> useItem(param);
            case DEFEND -> {
                this.defending = true;
                log.add(player.getName() + " bertahan; damage monster berikutnya dipotong 50%.");
            }
        }

        if (monster.getHp() <= 0) {
            finishWin();
            return;
        }

        this.state = BattleState.MONSTER_TURN;
        resolveMonsterTurn();
        if (this.state == BattleState.LOST) {
            return;
        }
        player.restoreMp(MP_REGEN_PER_TURN);
        this.state = BattleState.PLAYER_TURN;
    }

    public void surrender() {
        if (state == null || state.isFinished()) {
            throw new IllegalStateException("Tidak ada pertarungan yang bisa diserahkan.");
        }
        finishLoss(true);
    }

    public BattleState getState() { return state; }

    public BattleResult getResult() { return result; }

    public BattleLog getLog() { return log; }

    public Character getPlayer() { return player; }

    public Monster getMonster() { return monster; }

    private void useItem(int param) {
        List<Item> items = player.getInventory().getItems();
        if (param < 0 || param >= items.size()) {
            throw new IllegalArgumentException("Item tidak tersedia di tas.");
        }
        Item item = items.get(param);
        if (!player.getInventory().useItem(item, player)) {
            throw new IllegalStateException("Item tidak bisa dipakai sekarang.");
        }
        log.add(player.getName() + " memakai " + item.getName() + ".");
    }

    private void resolveMonsterTurn() {
        boolean special = monster.chooseAction();
        int damage = special ? monster.specialAbility() : monster.attack();
        if (defending) {
            damage = (int) (damage * (1.0 - DEFEND_DAMAGE_REDUCTION));
        }
        this.defending = false;
        if (damage > 0) {
            player.takeDamage(damage);
            log.add(monster.getName() + " memakai " + monster.getLastActionName()
                    + " dan menimbulkan " + damage + " damage.");
        } else {
            log.add(monster.getName() + " memakai " + monster.getLastActionName() + ".");
        }
        if (player.getHp() <= 0) {
            finishLoss(false);
        }
    }

    private void finishWin() {
        this.state = BattleState.WON;
        this.result = new BattleResult(true, monster.getReward(), false,
                "Kamu mengalahkan " + monster.getName() + ".");
        log.add(monster.getName() + " kalah. Kamu menang.");
    }

    private void finishLoss(boolean surrendered) {
        player.setHpToOne();
        this.state = BattleState.LOST;
        this.result = new BattleResult(false, new Reward(0, 0), surrendered,
                surrendered ? "Kamu menyerah." : "Kamu kalah.");
        log.add(surrendered ? "Kamu menyerah." : "Kamu kalah.");
    }

    private void requirePlayerTurn() {
        if (state != BattleState.PLAYER_TURN) {
            throw new IllegalStateException("Bukan giliran pemain.");
        }
    }
}
