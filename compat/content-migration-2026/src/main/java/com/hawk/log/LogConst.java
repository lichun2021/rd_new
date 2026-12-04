/*
 * Decompiled with CFR 0.152.
 */
package com.hawk.log;

import java.util.Arrays;
import java.util.Optional;

public class LogConst {
    private static <T extends IntConst> T valueOfEnum(T[] values, int value) {
        Optional<T> op = Arrays.stream(values).filter(o -> o.intVal() == value).findAny();
        if (op.isPresent()) {
            return op.get();
        }
        throw new RuntimeException("incorrect enum value : " + value);
    }

    public static enum InheritCondType {
        COND_MATCH_SUCC(0),
        VALID_ON(1),
        LOGOUT_TIME_LIMIT(2),
        COND_MATCH_NONE(3),
        NEW_SERVER_ROLE_EXIST(4);

        int value;

        private InheritCondType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum GundamKillType {
        ONCE_KILL(1),
        KILL(2);

        int value;

        private GundamKillType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum SoldierProtectEventType {
        TRIGGER_PROTECT(1),
        RECEIVE_UPLIMIT_DAY(2),
        RECEIVE_UPLIMIT_TOTAL(3);

        int value;

        private SoldierProtectEventType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum ClickEventType {
        FRIEND_ENTRANCE_CLICK(1),
        FRIEND_INVITE_CLICK(2);

        int value;

        private ClickEventType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum WarFlagOwnChangeType {
        PLACE(1),
        OCCUPY(2),
        LOSE(3),
        DESTROY(4);

        int value;

        private WarFlagOwnChangeType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum CrossStateType {
        CROSS_START(0),
        CROSS_FINISH(1),
        CROSS_EXIT(2),
        CROSS_FAIL(3);

        int value;

        private CrossStateType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum HeroSkillOperType {
        LEVELUP(0),
        MERGE(1),
        RESOLVE(2);

        int value;

        private HeroSkillOperType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum PowerChangeReason {
        OTHER(0),
        WARFARE_ATK(1),
        WARFARE_DEF(2),
        INIT_SOLDIER(3),
        INIT_PLAYER(4),
        COMMANDER_LVUP(5),
        BUILD_LVUP(6),
        BUILD_REMOVE(7),
        CITY_REPAIR(8),
        TECH_LVUP(9),
        AWARD_TRAP(10),
        AWARD_SOLDIER(11),
        TRAIN_SOLDIER(12),
        CURE_SOLDIER(13),
        MAKE_TRAP(14),
        CANCEL_TRAIN(15),
        CANCEL_CURE(16),
        CANCEL_TRAP(17),
        SOLDIER_DIE(18),
        SOLDIER_FIRST_AID(19),
        FIRE_SOLDIER(20),
        ARMY_BACK(21),
        HERO_ATTR_CHANGE(22),
        BUY_MONTHCARD(23),
        MONTHCARD_CHANGE(24),
        SUPER_SOLDIER_ATTR_CHANGE(25),
        LMJY_INIT(26),
        RECEIVE_PROTECT_SOLDIER(27),
        TBLY_INIT(28),
        ARMOUR_CHANGE(29),
        SW_INIT(30),
        CYBORG_INIT(31),
        CROSS_TECH_LVUP(32),
        EQUIP_RESRERCH_LEVEL_UP(33),
        PLANTTECH_CHANGE(34),
        PLANT_SCIENCE_LEVEL_UP(35),
        DYZZ_INIT(36),
        NATION_HOSPITAL_COLLECT(37),
        YQZZ_INIT(38),
        STAR_EXPLORE(39),
        MANHATTAN_BASE(40),
        MANHATTAN_SW(41),
        MECHA_CORE_TECH(42),
        MECHA_CORE_MODULE(43),
        XQHX_INIT(44),
        HOME_LAND_MODULE(45);

        int value;

        private PowerChangeReason(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum PowerType {
        OTHER(0),
        ARMY(1),
        BUILDING(2),
        TECHNOLOGY(3),
        HERO(4),
        COMMANDER(5),
        TRAP(6),
        MONTHCARD(7),
        PLANT_SCIENCE(8),
        SUPER_SOLDIER(9),
        ARMOUR(10),
        CROSS_TECH(11),
        PLANT_TECH(12),
        PLANT_SCHOOL(13),
        STAR_EXPLORE(14),
        MANHATTAN_BASE(15),
        MANHATTAN_SW(16),
        MECHA_CORE_TECH(17),
        MECHA_CORE_MODULE(18),
        HOME_LAND_MODULE(19);

        int value;

        private PowerType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum ArmySection {
        FREE(1),
        MARCH(2),
        TRAIN(3),
        TRAIN_FINISH(4),
        ADVANCE(5),
        ADVANCE_FINISH(6),
        WOUNDED(7),
        CURE(8),
        CURE_FINISH(9),
        TARALABS(10);

        int value;

        private ArmySection(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum ArmyChangeReason {
        MARCH(1),
        MARCH_BACK(2),
        MARCH_DIE(3),
        DEFENCE(4),
        TRAIN(5),
        TRAIN_FINISH(6),
        TRAIN_COLLECT(7),
        TRAIN_CANCEL(8),
        ADVANCE(9),
        ADVANCE_FINISH(10),
        ADVANCE_COLLECT(11),
        ADVANCE_CANCEL(12),
        CURE(13),
        CURE_FINISH(14),
        CURE_COLLECT(15),
        CURE_CANCEL(16),
        TARALABS_COLLECT(17),
        AWARD(18),
        FIRE(19),
        REMOVE_BUILDING(20),
        MARCH_FIX(21),
        GMSET(22),
        RECEIVE_PROTECT_SOLDIER(23),
        PLANT_ADVANCE(24),
        PLANT_ADVANCE_COST(25),
        PLANT_ADVANCE_COLLECT(26),
        NATION_HOSPITAL_COLLECT(27),
        PLANT_ADVANCE_CANCEL(28),
        BING_ZHOPNG_ZH(29),
        MARCH_FIX_SELF(30);

        int value;

        private ArmyChangeReason(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum GuildTechOperType {
        DONATE(1),
        RESET_DONATE_TIMES(2),
        RESEARCH(3);

        int value;

        private GuildTechOperType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum StoreHouseOperType {
        STOREHOUSE_EXCAVATE(1),
        STOREHOUSE_HELP(2),
        STOREHOUSE_SPEED(3),
        STOREHOUSE_HELP_REWARD(4),
        STOREHOUSE_REWARD(5),
        STOREHOUSE_QUERY_HELP(6),
        STOREHOUSE_REFRASH(7);

        int value;

        private StoreHouseOperType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum LotteryDrawType {
        LOTTERY_DRAW_TYPE_FREE(1),
        LOTTERY_DRAW_TYPE_SINGLE(2),
        LOTTERY_DRAW_TYPE_TEN(3);

        int value;

        private LotteryDrawType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum CityWallChangeType {
        NEW_BUILDING(1),
        CITY_ONFIRE(2),
        CITY_ONFIRE_EDN(3),
        CITY_MOVE_RECOVER(4),
        CITY_DEF_INC(5),
        CITY_DEF_CONSUME(6),
        CITY_OUTFIRE(7),
        CITY_REMOVE(8),
        CITY_WALL_REPAIR(9);

        int value;

        private CityWallChangeType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum ChapterMissionOperType {
        MISSION_REFRESH(0),
        COMPLETE_AWARD_TAKEN(1);

        int value;

        private ChapterMissionOperType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum TaskType {
        GENERAL_MISSION(1),
        STORY_MISSION(2),
        BATTLE_MISSION(3),
        MILESTONE_MISSION(4);

        int value;

        private TaskType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum ActivityClickType {
        REWARD_CLICK(1),
        PARTICIPATION_CLICK(2);

        int value;

        private ActivityClickType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum GiftType {
        OVERBALANCED_GIFT(1),
        PREFERENTIAL_GIFT(2),
        VIP_EXCLUSIVE_GIFT(3),
        RECHARGE_GIFT(4),
        SHOPPING_MALL_ITEM(5),
        VIP_STORE_ITEM(6),
        TRAVEL_SHOP_ITEM(7),
        TRAVEL_SHOP_GIFT(8),
        PUSH_GIFT(9),
        REVENGE_STORE_ITEM(10),
        TIMELIMIT_STORE_ITEM(11);

        int value;

        private GiftType(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static enum GuildAction {
        GUILD_SEARCH(1),
        GUILD_APPLAY(2),
        GUILD_DO_APPLAY(3),
        GUILD_INVIT(4),
        GUILD_CREATE(5),
        GUILD_DISSOLVE(6),
        GUILD_INVIT_MOVE_CITY(7),
        GUILD_SHARE_ATKREPORT(8),
        GUILD_MEMBER_JOIN(9),
        GUILD_MEMBER_QUIT(10),
        GUILD_MANOR_CREATE(11),
        GUILD_MANOR_COMPLETE(12),
        GUILD_MANOR_REMOVE(13),
        GUILD_BUILD_TOWER_COMPLETE(14),
        GUILD_BUILD_WAREHOUSE_COMPLETE(15),
        GUILD_BUILD_SUPERMINE_COMPLETE(16),
        GUILD_TOWER_REMOVE(17),
        GUILD_WAREHOUSE_REMOVE(18),
        GUILD_SUPERMINE_REMOVE(19),
        GUILD_ATK_MANOR(20),
        GUILD_ATK_BUILDING_MANOR_COM(21),
        GUILD_ATK_COMPLETE_MANOR_COM(22),
        GUILD_ACTION_23(23),
        GUILD_ACTION_24(24),
        GUILD_ACTION_25(25);

        int value;

        private GuildAction(int val) {
            this.value = val;
        }

        public int intVal() {
            return this.value;
        }
    }

    public static class PlayerExpResource {
        public static final int BUILDING_UPGRADE = 1;
        public static final int BUILDING_REBUILD = 2;
        public static final int BUILDING_CREATE = 3;
        public static final int BUILDING_REMVOE = 4;
        public static final int MISSION_AWARD = 5;
        public static final int CHAPTER_MISSION_AWARD = 6;
        public static final int DAILY_MISSION_AWARD = 7;
        public static final int TOOL_USE = 8;
        public static final int WORLD_MONSTER_AWARD = 9;
        public static final int STORE_HOUSE_AWARD = 10;
        public static final int GM_REVISE = 11;
        public static final int WORLD_EXPLORE = 12;
        public static final int ACTIVITY_AWARD = 13;
        public static final int PLOT_BATTLE_AWARD = 14;
        public static final int BATTLE_MISSION_AWARD = 15;
    }

    private static interface IntConst {
        public int intVal();
    }

    public static enum Channel implements IntConst
    {
        WX(1),
        QQ(2),
        GUEST(3),
        HAWK(4),
        APPLE(5);

        int value;

        private Channel(int val) {
            this.value = val;
        }

        @Override
        public int intVal() {
            return this.value;
        }

        public String strVal() {
            return this.name();
        }

        public String strLowerCase() {
            return this.name().toLowerCase();
        }

        public static Channel valueOf(int value) {
            return (Channel)LogConst.valueOfEnum((IntConst[])Channel.values(), (int)value);
        }
    }

    public static enum Platform implements IntConst
    {
        IOS(0),
        ANDROID(1);

        int value;

        private Platform(int val) {
            this.value = val;
        }

        @Override
        public int intVal() {
            return this.value;
        }

        public String strVal() {
            return this.name();
        }

        public String strLowerCase() {
            return this.name().toLowerCase();
        }

        public static Platform valueOf(int value) {
            return (Platform)LogConst.valueOfEnum((IntConst[])Platform.values(), (int)value);
        }
    }

    public static enum NetWork implements IntConst
    {
        _NULL(0),
        _WIFI(1),
        _2G(2),
        _3G(3),
        _4G(4);

        int value;

        private NetWork(int val) {
            this.value = val;
        }

        @Override
        public int intVal() {
            return this.value;
        }

        public String strVal() {
            String name = this.name();
            return name.substring(1);
        }

        public static NetWork valueOf(int value) {
            return (NetWork)LogConst.valueOfEnum((IntConst[])NetWork.values(), (int)value);
        }
    }

    public static enum TelecomOper implements IntConst
    {
        NULL(0),
        China_Unicom(1),
        China_Mobile(2),
        China_Telecom(3);

        int value;

        private TelecomOper(int val) {
            this.value = val;
        }

        @Override
        public int intVal() {
            return this.value;
        }

        public String strVal() {
            String name = this.name();
            return name.replace("_", " ");
        }

        public static TelecomOper valueOf(int value) {
            return (TelecomOper)LogConst.valueOfEnum((IntConst[])TelecomOper.values(), (int)value);
        }
    }

    public static class DefenderIdentity {
        public static final int CITY = 1;
        public static final int RES_FIELD = 2;
        public static final int QUARTER_FIELD = 3;
        public static final int GUILD_MANOR = 4;
        public static final int CAPITAL = 5;
        public static final int SUPER_WEAPON = 6;
        public static final int CROSS_FORTRESS = 7;
        public static final int WAR_FLAG = 8;
        public static final int XZQ = 9;
    }

    public static class GuildOperType {
        public static final int GUILD_CREATE = 1;
        public static final int GUILD_DISSOLVE = 2;
        public static final int GUILD_LEVELUP = 3;
        public static final int GUILD_JOIN = 4;
        public static final int GUILD_QUIT = 5;
        public static final int GUILD_KICKOUT = 6;
        public static final int GUILD_DEMISE = 7;
        public static final int GUILD_IMPEACHMENT = 8;
        public static final int GUILD_CHANGENAME = 9;
    }

    public static class BattleSubType {
        public static final int OTHER = 0;
        public static final int QUARTERED_BATTLE = 1;
        public static final int ATTACK_MONSTER = 2;
        public static final int ATTACK_PLAYER_CITY = 3;
        public static final int RES_FIELD_BATTLE = 4;
        public static final int MASS_MONSTER = 5;
        public static final int MASS_PLAYER_CITY = 6;
        public static final int ATTACK_NEW_MONSTER = 7;
        public static final int STRONG_POINT_BATTLE = 8;
        public static final int GUILD_MANOR_BATTLE = 9;
        public static final int ATTACK_PRESIDENT_FIELD = 10;
        public static final int ATTACK_SUPER_WEAPON = 11;
    }

    public static class BattleType {
        public static final int BATTLE_PVP = 1;
        public static final int BATTLE_PVE = 2;
    }

    public static class LogMsgType {
        public static final int OTHER = 0;
        public static final int MAIL = 1;
        public static final int WORLD = 2;
        public static final int GUILD = 3;
        public static final int PERSONAL = 4;
        public static final int FRIEND = 5;
        public static final int GUILD_ALL_MEMBER_MSG = 6;
        public static final int GUILD_ALL_MEMBER_MAIL = 7;
        public static final int GUILD_NOTICE_CHANGE = 8;
        public static final int GUILD_ANNOUNCEMENT_CHANGE = 9;
        public static final int GUILD_NAME_CHANGE = 10;
        public static final int GUILD_TAG_CHANGE = 11;
        public static final int GUILD_LEVEL_NAME_CHANGE = 12;
        public static final int CHAT_ROOM = 13;
        public static final int WORLD_BROADCAST = 14;
        public static final int CHANGE_CHARROOM_NAME = 15;
        public static final int GUILD_SIGN = 16;
        public static final int SIGNATURE = 17;
        public static final int CHANGE_MANOR_NAME = 18;
        public static final int CREATE_GUILD_NAME = 19;
        public static final int CREATE_GUILD_ANNOUNCE = 20;
        public static final int SEARCH_PLAYER = 21;
        public static final int SEARCH_GUILD = 22;
        public static final int CHANGE_NAME = 23;
        public static final int COUNTRY_NAME_CHANGE = 24;
        public static final int FRIEND_REMARK_CHANGE = 25;
        public static final int SEARCH_STRANGER = 26;
        public static final int WORLD_FAVORITE_ADD = 27;
        public static final int WORLD_MARCH_PRESET = 28;
        public static final int WORLD_FAVORITE_UPDATE = 29;
        public static final int SLIENCE_WORD = 30;
        public static final int REPORT_CONTENT = 31;
        public static final int ANCHOR = 32;
        public static final int CYBOR_TEAM_NAME = 33;
        public static final int TIBER_TEAM_NAME = 34;
        public static final int SCHEDULE_TITLE = 35;
    }

    public static class SnsType {
        public static final int SHOWOFF = 0;
        public static final int INVITE = 1;
        public static final int SENDHEART = 2;
        public static final int RECEIVEHEART = 3;
        public static final int SENDMAIL = 4;
        public static final int RECEIVEMAIL = 5;
        public static final int SHARE = 6;
        public static final int OTHER = 7;
        public static final int WORLD_CHAT = 8;
        public static final int GUILD_CHAT = 9;
        public static final int ROOM_CHAT = 10;
        public static final int WORLD_BROADCAST = 11;
        public static final int GUILD_ALL_MEMBER_MSG = 12;
        public static final int GUILD_ALL_MEMBER_MAIL = 13;
        public static final int CHANGE_CHARROOM_NAME = 14;
    }

    public static class IMoneyType {
        public static final int MT_GOLD = 0;
        public static final int MT_DIAMOND = 1;
        public static final int MT_MONEY = 2;
    }

    public static class AddOrReduce {
        public static final int ADD = 0;
        public static final int REDUCE = 1;
    }

    public static class ZoneAreaBase {
        public static final int IOS_QQ = 10000;
        public static final int ANDROID_QQ = 20000;
        public static final int IOS_WX = 30000;
        public static final int ANDROID_WX = 40000;
        public static final int GUEST = 50000;
    }

    public static enum LogInfoType {
        onlineInfo,
        heart,
        userlogin,
        userlogout,
        createuser,
        account_register,
        money_add,
        money_consume,
        goods_add,
        goods_sub,
        player_exp_flow,
        round_flow,
        sns_flow,
        guide_flow,
        vip_level_flow,
        task_flow,
        guild_flow,
        idip_flow,
        sec_talk_flow,
        sec_operation_flow,
        sec_battle_flow,
        world_resource_refresh_flow,
        world_resource_collect_flow,
        world_attack_monster_flow,
        guild_action,
        build_flow,
        gift_bag_flow,
        activity_click,
        resource_add,
        resource_sub,
        buy_month_card,
        hero_change,
        equip_change,
        sec_reporting,
        recharge_flow,
        external_purchase,
        wishing_cost_flow,
        travel_shop_gift_refresh,
        fund_active,
        commander_score_refresh,
        strongest_guild_person_score,
        build_lv_up_flow,
        train_flow,
        tech_research_flow,
        world_attack_foggy,
        foggy_box_flow,
        rts_flow,
        gacha_flow,
        gacha_item_flow,
        gacha_equip,
        gacha_equip_cost,
        push_gift_refresh,
        boundary_recharge_click,
        city_wall_data_flow,
        lottery_draw_flow,
        grab_res_limit,
        gift_refresh_flow,
        enter_gift,
        chapter_mission_flow,
        store_house_flow,
        guild_tech_flow,
        army_change,
        battle_flow,
        power_flow,
        tibetan_army_hole,
        detect_flow,
        hero_skill_change,
        hero_skill_equip,
        video_flow,
        anchor_gift,
        pandora_lottery,
        pandora_exchange,
        send_reward_mail,
        luckystar_lotter,
        eva_hotline,
        president_war,
        office_appoint,
        warrior_king,
        mecha_scenario,
        mecha_change,
        mecha_march,
        daily_mission,
        war_college_team,
        war_college_high,
        super_lab_item_op,
        super_lab_oper,
        cross_server,
        cross_player_score,
        cross_guild_score,
        cross_server_score,
        come_back_reward,
        come_back_achieve,
        come_back_exchange,
        come_back_buy,
        friend_recall,
        friend_back,
        treasure_hunt_tool_use,
        treasure_hunt_touch_reward,
        treasure_hunt_touch_monster,
        treasure_hunt_touch_resource,
        treasure_hunt_attack_monster,
        treasure_hunt_collect_resource,
        treasure_hunt_resource_battle,
        skill_cast,
        war_flag,
        custom_gift,
        auto_monster,
        college_create,
        college_dismiss,
        college_reward,
        voice_room,
        click_event,
        invite_task,
        order_exp_buy,
        order_auth_buy,
        order_exp_flow,
        order_flow,
        proctect_soldier,
        bounty_hunter_hit,
        hero_talent_change,
        hero_talent_random,
        hero_talent_select,
        plan_activity_lottery,
        daily_sign_sign,
        receive_soldier,
        time_limit_store,
        tiberium_cross,
        tiberium_sign_up,
        tiberium_match,
        tiberium_match_guild,
        tiberium_enter_room,
        tiberium_quit_room,
        tiberium_player_score,
        tiberium_guild_score,
        tiberium_battle_score,
        tiberium_build_score,
        tbly_player_honor,
        tbly_guild_honor,
        tiberium_nian_kill,
        tiberium_nuclear_shot,
        tbly_player_kill_monster,
        tbly_guild_use_order,
        tiberium_leagua_match,
        tiberium_leagua_join,
        tiberium_leagua_guild_war_info,
        tiberium_leagua_guild_manage_end,
        tiberium_leagua_player_war_info,
        tiberium_leagua_guild_season_reward,
        tiberium_leagua_player_season_reward,
        tiberium_leagua_quit_room,
        tiberium_leagua_enter_room,
        tiberium_leagua_player_score,
        tiberium_elo_score,
        sw_guild_honor,
        sw_quit_room,
        sw_enter_room,
        sw_join_guild,
        dress_send,
        spread_log,
        invest,
        lucky_discount_draw,
        lucky_discount_buy,
        cross_fortress_war,
        cross_fortress_occupy,
        hero_trial_receive,
        hero_trial_refresh_mission,
        hero_trial_complete,
        hero_trial_cost_refresh,
        hero_trial_cost_complete,
        revenge_shop,
        hero_back_exchange,
        hero_back_buy,
        black_tech_draw,
        black_tech_buy,
        black_tech_active,
        city_shield,
        armour_add,
        armour_unlock_suit,
        armour_resolve,
        armour_intensify,
        armour_inherit,
        armour_breakthrough,
        fully_armed_search,
        fully_armed_buy,
        pioneer_gift_buy,
        roulette_lottery,
        roulette_box,
        championship_guild,
        championship_player,
        vit_change,
        daily_active_change,
        skin_plan,
        hero_skin_change,
        daily_recharge,
        daily_recharge_new,
        guard_relation,
        guard_player_level,
        machine_awake_person_damage,
        mid_autumn_gift,
        gift_buy_voucher,
        ac_receive_mission,
        ac_finish_mission,
        ac_abandon_mission,
        ac_buy_times,
        kill_gundam,
        guard_value,
        time_limit_drop,
        hell_fire,
        ac_travel_shop_assist_achieve_finish,
        ac_travel_shop_refresh_cost,
        ac_redkoi_award,
        ac_redkoi_player_wish_cost,
        medal_treasure_lottery,
        divide_gold_open_red_envelope,
        player_share,
        player_share_fame_hall,
        pylon_march_reach,
        pylon_march_battle,
        evolution_exchange,
        evolution_exp_change,
        evolution_task,
        flight_plan_exchange,
        simulate_war_sign,
        simulate_war_encourage,
        simulate_war_adjust,
        scenario_entrance_click,
        command_academy_gift_buy,
        command_academy_rank,
        command_academy_buy_count,
        command_academy_simplify_gift_buy,
        command_academy_simplify_rank,
        command_academy_simplify_buy_count,
        christmas_task,
        christmas_task_receive,
        christmas_box,
        equip_black_market_refine,
        march_emotion,
        hero_collect,
        snowball_goal,
        cyborg_build_control,
        cyborg_nuclear_hit,
        cyborg_sign_up,
        cyborg_match_room,
        cyborg_match_team,
        cyborg_match_player,
        cyborg_enter_room,
        cyborg_quit_room,
        cyborg_player_score,
        cyborg_team_score,
        cyborg_nian_kill,
        resource_defense_build,
        resource_defense_steal,
        resource_defense_exp,
        chrono_gift_task_finish,
        chrono_gift_achieve_free_award,
        chrono_gift_unlock,
        dress_show_change,
        dress_god_change,
        recharge_fund_invest,
        recharge_fund_recharge,
        recharge_fund_reward,
        guild_shop_add,
        ss_armour_attr_change,
        armour_change,
        back_gift_lottery,
        power_send_message_send,
        cyborg_season_guild_score,
        cyborg_season_star,
        cyborg_season_team_rank_award,
        cyborg_season_team_star_award,
        exchange_decorate_level,
        ghost_secret_drew_result,
        ghost_secret_reset_info,
        ghost_secret_reward_info,
        exchange_decorate_mission,
        energies_self_score,
        energies_guild_score,
        energies_rank,
        virtual_laboratory_open,
        equip_research_level_up,
        dragon_boat_celebration_level_reward,
        dragon_boat_celebration_donate,
        dragon_boat_exchange,
        dragon_boat_gift_achieve,
        dragon_boat_lucky_bag_open,
        dragon_boat_recharge_days,
        medal_fund_reward_score,
        laboratory_op,
        armies_mass_open_sculpture,
        energy_invest_reward_score,
        supersoldier_invest_reward_score,
        overlord_blessing_info,
        new_order_exp_buy,
        new_order_auth_buy,
        new_order_exp_flow,
        new_order_flow,
        season_order_auth_buy,
        season_order_exp_flow,
        season_order_flow,
        tiberium_leagua_guild_info,
        tiberium_leagua_war_result,
        tiberium_leagua_new_signup_old,
        star_light_sign_award,
        star_light_sign_score,
        star_light_sign_choose,
        double_gift_buy,
        zk_remove_city,
        group_buy,
        ghost_tower_attack,
        ghost_tower_reward_email,
        ordnance_fortress_open,
        ordnance_fortress_advance,
        cake_share_reward_achieve,
        equip_carftsman_attr,
        red_package_open,
        battle_field_dice,
        battle_field_dice_reward,
        battle_field_buy_gift,
        activity_achieve,
        celebration_food_make,
        fire_works_for_buff_active,
        armament_exchange_first,
        order_equip_exp_buy,
        order_equip_auth_buy,
        order_equip_exp_flow,
        order_equip_flow,
        greet_activity_item_index,
        xzq_guild_participate,
        xzq_guild_signup,
        xzq_npc_attacked,
        xzq_control,
        xzq_record_damage,
        xzq_record_fist_occupy,
        xzq_record_occupy,
        xzq_player_participate,
        xzq_guild_signup_cancel,
        xzq_control_time,
        xzq_init_remove,
        xzq_gift_send,
        super_discount_draw,
        super_discount_buy,
        global_sign,
        alliance_celebrate_score,
        alliance_celebrate_reward,
        return_puzzle_flow,
        plant_factory_flow,
        plant_tech_flow,
        resource_defense_skill_refresh,
        resource_defense_skill_effect,
        fire_reignite_receive_box,
        plant_fortress_open,
        plant_fortress_advance,
        player_usertag_change,
        account_inherit_flow,
        inherit_cond_result,
        military_prepare_advanced_reward,
        fire_reignite_receive_box_two,
        peak_honour_score,
        time_limit_buy,
        time_limit_buy_water,
        christmas_recharge,
        login_fund_two_buy,
        coreplate_score_box,
        hong_fu_gift_unlock,
        hong_fu_gift_reward,
        asa_info,
        server_statistic,
        agency_levelup,
        agency_award,
        agency_refresh,
        agency_box,
        agency_complete,
        redblue_ticket_flow,
        plant_soldier_flow,
        dress_treasure_random,
        dress_treasure_reset,
        time_limit_client,
        login_power,
        lucky_box_random,
        plant_secret,
        obelisk_award,
        obelisk_mission,
        prestressing_loss,
        dyzz_battle_result,
        dyzz_match_time,
        dyzz_guild_use_order,
        dyzz_battle_score,
        dyzz_season_score_change,
        nation_hospital_del,
        nation_recover_queue,
        nation_accept_count,
        nation_speed_recover,
        nation_shop_exchange,
        nation_warehouse_donate,
        nation_shippart_consume,
        nation_status_change,
        nation_rebuild,
        nation_building_upgrade_start,
        nation_building_upgrade_end,
        nation_build_support,
        nation_build_quest_start,
        nation_build_quest_cancel,
        nation_build_quest_over,
        nation_build_quest_refresh,
        nation_build_item_use,
        nation_ship_upgrade_start,
        nation_ship_upgrade_cancel,
        nation_ship_upgrade_over,
        nation_ship_upgrade_assist,
        nation_misison_receive,
        nation_misison_giveup,
        nation_misison_failed,
        nation_misison_finish,
        nation_misison_delete,
        nation_misison_buy,
        nation_misison_disapper,
        alliance_wish_sign,
        alliance_wish_help,
        heaven_blessing_pay,
        heaven_blessing_active,
        heaven_blessing_award,
        heaven_blessing_random_award,
        heaven_blessing_open,
        grateful_benefits_award,
        honor_repay_buy_reward,
        dyzz_occupy,
        dyzz_achieve_reach,
        dyzz_achieve_take,
        pdd_order_create,
        pdd_order_done,
        pdd_order_fail,
        pdd_buy_alone,
        change_svr_apply,
        change_svr_cancel,
        change_svr_real,
        luck_get_gold_num,
        luck_get_gold_win,
        back_to_new_fly_old,
        back_to_new_fly,
        star_explore_up,
        star_explore_jump,
        star_explore_up_log,
        star_explore_jump_log,
        supply_crate_score_self,
        supply_crate_score_guild,
        xhjz_join,
        xhjz_quit,
        xhjz_finish,
        xhjz_team,
        xhjz_member,
        xhjz_season_match,
        xhjz_season_result,
        xhjz_season_qualifier,
        xhjz_season_final,
        guild_back_buff,
        new_start_active,
        honor_repay_receive_reward,
        nation_tech_tool,
        nation_tech_research,
        nation_tech_giveup,
        nation_tech_finish,
        nation_tech_help,
        nation_tech_skill,
        super_vip_active,
        cross_tech_research_flow,
        lover_meet_ending,
        plant_science_research_flow,
        cross_activity_player_strength,
        cross_activity_team_param,
        cross_activity_match_power,
        cross_activity_match,
        cross_activity_start,
        cross_activity_score_add,
        cross_activity_score_box,
        cross_activity_self_score_rank,
        cross_activity_mission,
        cross_activity_talent,
        cross_activity_pylon_march,
        cross_activity_self_talent_rank,
        cross_activity_occupy_president,
        cross_activity_control_president,
        cross_activity_send_gift,
        cross_activity_receive_box,
        cross_activity_guild_score_rank,
        cross_activity_guild_talent_rank,
        cross_activity_server_score_rank,
        cross_activity_gen_box,
        cross_activity_pylon_refresh,
        march_speed_item_use,
        hero_wish_choose,
        alliance_wish_gift_buy,
        alliance_wish_achieve,
        guild_detail,
        honour_hero_befell_lottery,
        client_tlog,
        strength,
        share_glory_donate,
        share_glory_energy_levelup,
        cross_activity_fight_guild,
        newyear_lottery_paygift,
        newyear_lottery_result,
        newyear_lottery_achieve,
        yqzz_declare_war,
        yqzz_build_control_change,
        yqzz_build_guild_control_count,
        yqzz_player_rank_reward,
        yqzz_guild_rank_reward,
        yqzz_country_rank_reward,
        yqzz_achieve_reward,
        yqzz_match,
        yqzz_match_power,
        yqzz_battle_start_power,
        yqzz_enter_room,
        yqzz_quit_room,
        yqzz_room_info,
        super_soldier_energy,
        tiberium_player_war_info,
        machine_lab_drop,
        machine_lab_contribute,
        machine_lab_order_reward,
        machine_lab_exchange,
        space_mecha_point,
        space_mecha_place,
        space_mecha_def_war,
        space_mecha_atk_stronghold,
        space_mecha_collect,
        space_mecha_stage_end,
        space_mecha_def_change,
        guild_formation,
        celebration_fund_gift_buy,
        celebration_fund_score_buy,
        gold_baby_find_reward,
        newbie_train,
        plant_soldier_military_upgrade,
        offensive_march,
        planet_explore_refresh,
        planet_explore_point_remove,
        planet_explore_draw,
        planet_explore_collect,
        grow_up_boost_achieve_score,
        grow_up_boost_item_score,
        grow_up_boost_score_achieve_reward_take,
        grow_up_boost_score_achieve_page_change,
        grow_up_boost_exchange_group,
        grow_up_boost_buy_gift,
        grow_up_boost_item_recover,
        inherit_new_start,
        month_card_exchange,
        month_card_custom,
        buff_change,
        manhattan_stage_up,
        manhattan_level_up,
        manhattan_create,
        manhattan_deploy,
        lottery_ticket_use,
        lottery_ticket_assist_send,
        lottery_ticket_assist_back,
        lottery_ticket_item_recover,
        back_immgration_start,
        back_soldier_exchange_start,
        plant_weapon_shop_buy,
        shooting_practice_game,
        xhjz_fuel_distribute,
        star_invest_recharge_reward,
        star_invest_free_reward,
        star_invest_explore_start,
        star_invest_explore_speed,
        star_invest_explore_reward,
        merge_invite_oper,
        merge_invite_vote,
        merge_vote_result,
        best_prize_draw,
        best_prize_pool_add,
        fgyl_sign_up,
        fgyl_create_room,
        fgyl_join_room,
        fgyl_exit_room,
        fgyl_over_room,
        fgyl_fight_reward,
        fgyl_rank_reward,
        quest_treasure_game_refersh,
        quest_treasure_game_point_choose,
        quest_treasure_game_random_walk,
        quest_treasure_game_random_item_buy,
        quest_treasure_shop_buy,
        daily_rank_log,
        submarine_war_game_start,
        submarine_war_game_pass,
        submarine_war_game_over,
        submarine_war_shop_buy,
        submarine_war_game_count_buy,
        submarine_war_rank_reward,
        submarine_war_order_exp_add,
        submarine_war_order_reward,
        honor_mobilize_choose,
        honor_mobilize_lottery,
        mecha_core_tech_flow,
        mecha_core_slot_flow,
        mecha_core_module_flow,
        mecha_core_module_oper,
        mecha_core_module_attr_replace,
        mecha_core_suit_flow,
        merge_compete_target_reward,
        merge_compete_gift_reward,
        merge_compete_rank_calc,
        merge_compete_gift_score,
        merge_compete_server_score,
        core_explore_mining,
        core_explore_tech,
        core_explore_new_mine,
        guild_team_mamage_member,
        xqhx_join_battle,
        xqhx_exit_battle,
        xqhx_sign_up,
        xqhx_battle_over,
        xqhx_send_award,
        after_comp_send_gift,
        after_comp_dist_bigaward,
        after_comp_rec_bigaward,
        season_puzzle_send,
        season_puzzle_set,
        mass_battle_flow,
        guild_dragon_attack_appoint,
        guild_dragon_attack_open,
        guild_dragon_attack_end,
        guild_dragon_attack_fight,
        guild_dragon_attack_reward,
        auto_mass_jion_open,
        auto_mass_jion_start,
        auto_mass_jion_suc,
        hot_blood_war_army_flow,
        schedule_system,
        schedule_guild,
        material_transport,
        cross_season_score,
        cross_season_battle_reward,
        cross_season_final_rank,
        cross_season_final_reward,
        home_land_active_attr,
        home_land_upgrade,
        home_land_like,
        secondary_build_queue_free_use,
        alliance_rush_achieve_reward,
        alliance_rush_draw_reward,
        ann7_party_join_room,
        ann7_party_kickout,
        ann7_party_open_room,
        ann7_party_room_diss,
        ann7_party_shop_buy,
        ann7_party_start,
        armour_immort_game_end,
        armour_immort_intensify,
        armour_immort_reshape,
        armour_immort_shop_buy,
        guild_science_up,
        hero_rise_skill,
        home_land_resolve,
        luxury_dress_change_reward,
        luxury_dress_exchange,
        luxury_dress_shop_buy,
        push_event,
        xqhx_season_final,
        xqhx_season_match,
        xqhx_season_qualifier,
        xqhx_season_result;

    }

    public static class LoginType {
        public static final int NO_FIRST_LOGIN = 0;
        public static final int FIRST_LOGIN = 1;
    }

    public static class LogLevel {
        public static final int DEBUG = 0;
        public static final int INFO = 1;
        public static final int ERROR = 2;
    }

    public static class LogType {
        public static final int TLOG = 1;
    }

    /** Authored v1 log values; see authored-library-v1.json. */
    public static enum PushEventType {
        CITY_SHIELD_BROKEN(1),
        VIT_FULL(2),
        PUSH_EVENT(3),
        CITY_BE_ATTACKED(4),
        SUPER_WEAPON(5),
        YURI_EVENT(6),
        PRESIDENT(7),
        DUNGEON_XQHX(8),
        DUNGEON_CYBOR(9),
        DUNGEON_XHJZ(10),
        DUNGEON_TIBERIUM(11),
        STAR_WARS(12);
        private final int value;
        private PushEventType(int value) { this.value = value; }
        public int intVal() { return this.value; }
    }

    /** Restored from existing LogUtil bytecode, not an authored platform ID. */
    public static class PlatHarmonyParam {
        public static final int PLAT_ID = 12;
        public static final String CHANNEL_ID = "39000001";
    }
}

