# 2026 content migration compatibility library

This independent source overlay recovers only Action, LogConst, TimeUtil and GameConst from the original lib/gamelib.jar (CFR 0.152). Every old enum name, order, numeric domain and API is retained. The only decompiler correction is Optional<T> and removal of the redundant T cast in LogConst.valueOfEnum.

authored-library-v1.json is immutable: 40 directly required Actions append at 1201..1240 with expVal=-1; 23 LogInfoType entries append at 642..664; MILESTONE_MISSION is 4; PushEventType values are 1..12 in recorded order. These are authored encodings, not recovered official analytics codes. Seven guarded-only unused Action names are intentionally excluded. Future additions must append without moving v1 entries.

Harmony platform 12/channel 39000001 and message 4543 are restored from actual old compiled consumers. provenance.json binds their evidence and recovered source hashes. Those consumers never enter the compile classpath.

getHourTime(long) uses the input Instant and actual HawkTime calendar timezone. It retains the actual offset through repeated DST hours and throws on a truncated result outside long epoch-millisecond range. Existing isNeedReset is unchanged.

Build with an explicit JDK8 and build-dependencies.json using the client Dev_Tools/ContentMigration2026/build_compat_gamelib.py CLI. Output must be a new isolated directory outside the server tree. Successful result.json with no changed_inputs is the consumption contract. The helper replaces only the four class families, checks exact generated entries, rejects signatures/duplicates/test entries, and preserves every other original entry byte-for-byte. It never overwrites lib/gamelib.jar. No full-server, game, DB, cross-server or deployment acceptance is claimed here.

Task2 concrete full-activity compiler diagnostics additionally required seven MsgId constants. recovered-activity-messages-v1.json binds their exact inlined onOpen/callBack values from the existing actual activity JAR: ALLIANCE_RUSH_INIT=4544, ANN7_PARTY_384_INIT=3269, ARMOUR_IMMORT_INIT=4546, DREAMY_CONSTRUCTION_INIT=4542, FIND_STORE_HOUSE_INIT=4545, LUXURY_DRESS_INIT=3271, NEW_YEAR_STORE_INIT=3270. All are recovered, mutually unique, and collision-free against all 515 accepted Task1 MsgIds. They append without changing any old member, API or immutable authored v1 assignment. This old JAR supplies provenance only and never enters the build classpath.
