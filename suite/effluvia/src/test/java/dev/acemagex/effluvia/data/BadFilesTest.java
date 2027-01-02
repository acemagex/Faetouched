package dev.acemagex.effluvia.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What a data file can get wrong: each fault is told at its place, and the file is left out whole. */
class BadFilesTest {

    private static final String UP = "{'format':1,'cloud':'t:up_cloud','fluid':'t:up','density':-1000,'interval':2}";
    private static final String DOWN = "{'format':1,'cloud':'t:down_cloud','fluid':'t:down','density':400,'interval':4}";

    /** Everything is there but names that end in "none"; clouds of "up" rise; blocks have only "lit" and "age". */
    private static final GameNames NAMES = new GameNames() {
        @Override
        public boolean has(final Kind kind, final String id) {
            return !id.endsWith("none");
        }

        @Override
        public boolean gives(final String block) {
            return block.contains("rot");
        }

        @Override
        public boolean stands(final String fluid) {
            return !fluid.endsWith("vapour");
        }

        @Override
        public boolean air(final String block) {
            return block.endsWith("air");
        }

        @Override
        public boolean hasState(final String block, final String property, final String value) {
            return property.equals("lit") && value.equals("true") || property.equals("age") && value.equals("7");
        }

        @Override
        public Cloud cloud(final String block) {
            return block.endsWith("none") ? Cloud.NONE : block.contains("foreign") ? Cloud.FOREIGN : block.contains("up") ? Cloud.RISING : Cloud.SINKING;
        }
    };

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    /** Reads two good gases and one more file, {@code t:zz}. */
    private static DefinitionReader.Loaded read(final String kind, final String text) {
        final Map<String, Map<String, JsonElement>> files = new HashMap<>();
        files.put("gas", new TreeMap<>(Map.of("t:up", json(UP), "t:down", json(DOWN))));
        files.computeIfAbsent(kind, k -> new TreeMap<>()).put("t:zz", json(text));
        return DefinitionReader.read(files, Map.of(), NAMES);
    }

    private static List<String> faults(final String kind, final String text) {
        return read(kind, text).refused().getOrDefault(kind + " t:zz", List.of());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            "block":"t:b"             | "block":"t:none"           | rig.block: there is no block
            "block":"t:b"             | "block":"#t:b"             | rig.block: must be an id
            "block":"t:b"             | "block":"t:b","gas":"t:down" | rig: can name only one of gas, block, fluid
            "block":"t:b",            | "fluid":"t:vapour",        | rig.fluid: t:vapour has no block
            "block":"t:b",            | "gas":"t:gone",            | rig.gas: there is no gas t:gone
            "block":"t:b",            | "state":{"lit":true},      | rig.state: needs block
            "block":"t:b"             | "block":"t:b","layers":2   | rig.layers: needs gas
            "block":"t:b"             | "block":"t:b","state":{"litt":true} | rig.state: t:b cannot have litt=true
            "floor":"t:f"             | "floor":"t:none"           | rig.floor: there is no block
            "cells":2                 | "cells":5                  | rig.cells: must be a whole number from 1 to 4
            "expect":"it goes"        | "expect":""                | rig.expect: must be 1 to 300 plain characters
            "with":[{"block":"#t:b"}] | "when":["sky"]             | rig.block: is for a rule with partners
            """)
    void rig(final String from, final String to, final String fault) {
        expectOne("reaction", "{\"format\":1,\"order\":1,\"gas\":\"t:up\",\"with\":[{\"block\":\"#t:b\"}],\"consume\":1,"
                + "\"rig\":{\"block\":\"t:b\",\"floor\":\"t:f\",\"cells\":2,\"expect\":\"it goes\"}}", from, to, fault);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            "expect":"it goes"        | "floor":"t:f"              | rig.floor: is for a rule with partners
            "expect":"it goes"        | "cells":2                  | rig.cells: is for a rule with partners
            """)
    void rigAlone(final String from, final String to, final String fault) {
        expectOne("reaction", "{\"format\":1,\"order\":1,\"gas\":\"t:up\",\"when\":[\"sky\"],\"consume\":1,\"rig\":{\"expect\":\"it goes\"}}", from, to, fault);
    }

    /** Changes one thing in a good file and expects one fault that begins so. */
    private static void expectOne(final String kind, final String good, final String from, final String to, final String fault) {
        assertEquals(List.of(), faults(kind, good), "the good file");
        assertTrue(good.contains(from), from);
        final List<String> got = faults(kind, good.replace(from, to));
        assertEquals(1, got.size(), got.toString());
        assertTrue(got.getFirst().startsWith(fault), got.getFirst() + " should begin with " + fault);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            "format":1                | "format":2                 | t:zz: format 2 is newer
            "cloud":"t:up2_cloud"     | "cloud":"t:none"           | cloud: there is no block t:none with layers
            "cloud":"t:up2_cloud"     | "cloud":"t:up_cloud"       | cloud: t:up_cloud is taken by gas t:up
            "fluid":"t:up2"           | "fluid":"t:up"             | fluid: t:up is taken by gas t:up
            "fluid":"t:up2"           | "fluid":"t:none"           | fluid: there is no fluid t:none
            "density":-1000           | "density":"heavy"          | density: must be a whole number
            "density":-1000           | "density":-0.5             | density: must be a whole number
            "density":-1000,          |                            | density: is missing
            "interval":2              | "interval":0               | interval: must be a whole number from 1
            "interval":2              | "interval":1.5             | interval: must be a whole number
            "drift":0.5               | "drift":1.5                | drift: must be a number from 0 to 1
            "ceiling":"top"           | "ceiling":"roof"           | ceiling: must be a whole number
            "a:b":100                 | "ab":100                   | ceilings.ab: is no id
            "after":20                | "after":0                  | settles.after: must be a whole number
            "into":"t:water"          | "into":"t:none"            | settles.into: there is no fluid
            "into":"t:water"          | "into":"t:vapour"          | settles.into: t:vapour has no block
            "seconds":5               | "secs":5,"seconds":5       | effects[0].secs: is no key
            "effect":"t:slow"         | "effect":"t:none"          | effects[0].effect: there is no mob effect
            "damage":"t:hot"          | "damage":"t:none"          | effects[1].damage: there is no damage type
            "damage":"t:hot","amount":1 | "amount":1               | effects[1]: needs exactly one of effect, damage
            """)
    void gas(final String from, final String to, final String fault) {
        final String good = "{\"format\":1,\"cloud\":\"t:up2_cloud\",\"fluid\":\"t:up2\",\"density\":-1000,\"interval\":2,\"drift\":0.5,\"ceiling\":\"top\","
                + "\"ceilings\":{\"a:b\":100},\"settles\":{\"into\":\"t:water\",\"after\":20},"
                + "\"effects\":[{\"effect\":\"t:slow\",\"seconds\":5},{\"damage\":\"t:hot\",\"amount\":1}]}";
        if (to != null && to.contains("secs") || from.startsWith("\"damage\":\"t:hot\",")) {
            // These two leave more than one fault behind; the first is the one that matters.
            assertTrue(faults("gas", good.replace(from, to)).getFirst().startsWith(fault), faults("gas", good.replace(from, to)).toString());
            return;
        }
        expectOne("gas", good, from, to == null ? "" : to, fault);
    }

    @Test
    void aGasMovesAsItsCloudHangs() {
        assertTrue(faults("gas", UP.replace("t:up_cloud", "t:down2_cloud").replace("t:up'", "t:x'")).getFirst().startsWith("density: makes the gas rise"));
        assertTrue(faults("gas", DOWN.replace("t:down_cloud", "t:d_cloud").replace("t:down'", "t:x'").replace("400", "0")).getFirst().startsWith("density: must not be 0"));
        assertTrue(faults("gas", DOWN.replace("t:down_cloud", "t:d_cloud").replace("t:down'", "t:x','ceiling':'top'")).getFirst().startsWith("ceiling: is for a gas that rises"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            "order":10,               |                                      | order: is missing
            "gas":"t:up"              | "gas":"t:gone"                       | gas: there is no gas t:gone
            {"gas":"t:down"}          | {"gas":"t:up"}                       | with[0].gas: is the reacting gas itself
            {"gas":"t:down"}          | {}                                   | with[0]: needs exactly one of
            [{"gas":"t:down"}]        | []                                   | with: must be a list of at least one
            "when":["sky"]            | "when":["night"]                     | when[0]: must be one of always
            "when":["sky"]            | "when":["sky","sky"]                 | when[1]: sky is there twice
            "chance":0.5              | "chance":0                           | chance: must be above 0
            "min_layers":2            | "min_layers":9                       | min_layers: must be a whole number from 1 to 8
            "consume":1               | "consume":"most"                     | consume: must be a whole number
            "consume":1               | "consume":0                          | consume: may be 0 only
            "layers":1                | "layers":9                           | result.layers: must be a whole number
            "layers":1                | "layers":1,"ratio":2                 | result.ratio: and layers both say
            "at":"partner"            | "at":"self"                          | result.when_full: is for a product placed at the partner
            "at":"partner"            | "at":"above"                         | result.at: must be one of
            "particle":"t:ash"        | "particle":"t:none"                  | burst.particle: there is no particle
            "vibration":false         | "vibration":"t:none"                 | vibration: there is no game event
            "bleach_radius":2         | "bleach_radius":5                    | bleach_radius: must be a whole number from 1 to 4
            "skip_ultrawarm":true     | "skip_ultrawarm":"yes"               | skip_ultrawarm: must be true or false
            "skip_ultrawarm":true     | "skipUltraWarm":true                 | skipUltraWarm: is no key of this file
            """)
    void reaction(final String from, final String to, final String fault) {
        final String good = "{\"format\":1,\"order\":10,\"gas\":\"t:up\",\"with\":[{\"gas\":\"t:down\"}],\"when\":[\"sky\"],\"chance\":0.5,\"min_layers\":2,"
                + "\"consume\":1,\"consume_other\":1,\"result\":{\"gas\":\"t:down\",\"layers\":1,\"at\":\"partner\",\"when_full\":\"flip\"},"
                + "\"burst\":{\"particle\":\"t:ash\",\"count\":8},\"vibration\":false,\"bleach_radius\":2,\"skip_ultrawarm\":true}";
        final String bad = good.replace(from, to == null ? "" : to);
        assertEquals(List.of(), faults("reaction", good), "the good file");
        final List<String> got = faults("reaction", bad);
        assertTrue(!got.isEmpty() && got.getFirst().startsWith(fault), got + " should begin with " + fault);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            {"block":"t:ice","at":"partner"}  | {"block":"t:ice","at":"self"}       | consume: must be "all" or 8: the block
            {"block":"t:ice","at":"partner"}  | {"fluid":"t:w","at":"self"}         | consume: must be "all" or 8: the fluid
            {"block":"t:ice","at":"partner"}  | {"block":"t:ice"}                   | result.at: is missing
            {"block":"t:ice","at":"partner"}  | {"block":"t:none","at":"partner"}   | result.block: there is no block
            {"block":"t:ice","at":"partner"}  | {"block":"t:ice","fluid":"t:w","at":"partner"} | result: needs exactly one of
            {"block":"t:ice","at":"partner"}  | {"state":{}}                        | result.state: names no property
            {"block":"t:ice","at":"partner"}  | {"tick":0}                          | result.tick: must be a whole number
            {"block":"t:ice","at":"partner"}  | {"gas":"t:down","at":"partner"}     | result.at: "partner" needs partners that are all gases
            {"block":"t:ice","at":"partner"}  | {"fluid":"t:vapour","at":"partner"} | result.fluid: t:vapour has no block
            {"fluid":"#t:w","source":true}    | {"block":"t:b","state":{"litt":true}} | with[0].state: t:b cannot have litt=true
            {"fluid":"#t:w","source":true}    | {"block":"t:b","state":{"age":6.5}} | with[0].state.age: is no block state
            {"fluid":"#t:w","source":true}    | {"gas":"t:down"}                    | result: changes the partner
            {"fluid":"#t:w","source":true}    | {"fluid":"#t:w","growing":true}     | with[0].growing: is no key
            {"particle":"t:ash"}              | {"power_per_layer":1,"max_power":8} | burst: must be particles
            "consume":1                       | "consume":1,"consume_other":1       | consume_other: is for a rule with a partner gas
            """)
    void blockResult(final String from, final String to, final String fault) {
        final String good = "{\"format\":1,\"order\":10,\"gas\":\"t:up\",\"with\":[{\"fluid\":\"#t:w\",\"source\":true}],\"consume\":1,"
                + "\"result\":{\"block\":\"t:ice\",\"at\":\"partner\"},\"burst\":{\"particle\":\"t:ash\"}}";
        assertEquals(List.of(), faults("reaction", good), "the good file");
        final List<String> got = faults("reaction", good.replace(from, to));
        assertTrue(!got.isEmpty() && got.getFirst().startsWith(fault), got + " should begin with " + fault);
    }

    @Test
    void otherKinds() {
        final String intake = "{'format':1,'gas':'t:up','block':'#t:ice','every':200}";
        expectOne("intake", intake, "200", "0", "every: must be a whole number");
        expectOne("intake", intake, "#t:ice", "#ice", "block: must be an id or a #tag");
        final String sensor = "{'format':1,'block':'t:bed','gases':['t:up'],'faces':['up','down'],'min_faces':2,'every':20,'property':'lit'}";
        expectOne("sensor", sensor, "'down'", "'left'", "faces[1]: must be one of up");
        expectOne("sensor", sensor, "'min_faces':2", "'min_faces':3", "min_faces: must be a whole number from 1 to 2");
        expectOne("sensor", sensor, "'every':20", "'every':19", "every: must be a whole number from 20");
        expectOne("sensor", sensor, "'t:up'", "'t:gone'", "gases: there is no gas t:gone");
        expectOne("sensor", sensor, "'lit'", "'Lit'", "property: must be a name");
        expectOne("sensor", sensor, "'lit'", "'litt'", "property: t:bed cannot have litt=true");
        expectOne("sensor", sensor, "'every':20", "'every':20,'spend':17", "spend: must be a whole number from 0 to 16");
        final String mask = "{'format':1,'item':'t:mask','gases':['t:up']}";
        expectOne("mask", mask, "t:mask", "t:none", "item: there is no item");
        expectOne("mask", mask, "'t:up'", "'t:up','t:up'", "gases[1]: t:up is there twice");
        final String detector = "{'format':1,'item':'t:lamp','signals':{'t:up':'blue'}}";
        expectOne("detector", detector, "'t:up'", "'t:gone'", "signals: there is no gas");
        expectOne("detector", detector, "'t:up':'blue'", "", "signals: is empty");
        final String bleach = "{'format':1,'order':1,'from':'#t:wool','to':'t:white','except':['t:red']}";
        expectOne("bleach", bleach, "t:white", "t:none", "to: there is no block");
        expectOne("bleach", bleach, "t:red", "t:none", "except: there is no block");
        expectOne("bleach", bleach, "t:white", "t:air", "to: must not be air");
    }

    @Test
    void whatABlockThatGivesGasCanGetWrong() {
        final String rot = "{'format':1,'block':'t:rot','gas':'t:up','layers':2,'turns_into':'t:mud','turn_chance':0.5}";
        assertEquals(List.of(new Definitions.Emission("t:zz", "t:rot", "t:up", 2, 1, "t:mud", 0.5)), read("emission", rot).definitions().emissions());
        assertEquals(List.of(new Definitions.Emission("t:zz", "t:rot", "t:up", 1, 0.25, null, 1)),
                read("emission", "{'format':1,'block':'t:rot','gas':'t:up','chance':0.25}").definitions().emissions());
        expectOne("emission", rot, "t:rot", "t:stone", "block: t:stone is not made by EffluviaApi.giving");
        expectOne("emission", rot, "t:up", "t:gone", "gas: there is no gas t:gone");
        expectOne("emission", rot, "'layers':2", "'layers':9", "layers: must be a whole number from 1 to 8");
        expectOne("emission", rot, "t:mud", "t:none", "turns_into: there is no block");
        expectOne("emission", rot, "t:mud", "t:rot", "turns_into: is the block itself");
        expectOne("emission", rot, "0.5", "0", "turn_chance: must be above 0");
        expectOne("emission", rot, "'turns_into':'t:mud',", "", "turn_chance: needs turns_into");
        expectOne("emission", rot, "'layers':2", "'chance':0", "chance: must be above 0");
    }

    @Test
    void oneFileLeftOutTakesOnlyWhatNeedsIt() {
        final Map<String, Map<String, JsonElement>> files = Map.of(
                "gas", Map.of("t:up", json(UP), "t:down", json(DOWN.replace("400", "'x'"))),
                "reaction", Map.of(
                        "t:needs", json("{'format':1,'order':1,'gas':'t:up','with':[{'gas':'t:down'}],'consume':1}"),
                        "t:free", json("{'format':1,'order':2,'gas':'t:up','when':['always'],'consume':1}")));
        final DefinitionReader.Loaded l = DefinitionReader.read(files, Map.of("mask t:torn", "could not be read"), NAMES);
        assertEquals(List.of("t:up"), l.definitions().gases().stream().map(GasFile::id).toList());
        assertEquals(List.of("t:free"), l.definitions().reactions().stream().map(Reaction::id).toList());
        assertEquals(List.of("with[0].gas: there is no gas t:down: its file was refused"), l.refused().get("reaction t:needs"));
        assertEquals(List.of("could not be read"), l.refused().get("mask t:torn"));
        assertEquals(3, l.refused().size());
    }

    @Test
    void whatTheSmallFilesSay() {
        final List<Condition> snowy = List.of(Condition.SNOWY);
        assertEquals(List.of(new Definitions.Intake("t:zz", "t:up", "#t:ice", 200, snowy)),
                read("intake", "{'format':1,'gas':'t:up','block':'#t:ice','every':200,'when':['snowy']}").definitions().intakes());
        assertEquals(List.of(new Definitions.Sensor("t:zz", "t:bed", Set.of("t:up", "t:down"), List.of("up", "down"), 3, 2, 5, 40, "lit")),
                read("sensor", "{'format':1,'block':'t:bed','gases':['t:up','t:down'],'faces':['up','down'],'min_layers':3,'min_faces':2,'spend':5,'every':40,'property':'lit'}")
                        .definitions().sensors());
        assertEquals(List.of(new Definitions.Sensor("t:zz", "t:bed", Set.of("t:up"), DefinitionReader.FACES, 1, 1, 0, 20, null)),
                read("sensor", "{'format':1,'block':'t:bed','gases':['t:up']}").definitions().sensors());
        assertEquals(List.of(new Definitions.Mask("t:zz", "t:mask", Set.of("t:up"))), read("mask", "{'format':1,'item':'t:mask','gases':['t:up']}").definitions().masks());
        assertEquals(List.of(new Definitions.Detector("t:zz", "t:lamp", Map.of("t:up", "blue"))),
                read("detector", "{'format':1,'item':'t:lamp','signals':{'t:up':'blue'}}").definitions().detectors());
        assertEquals(List.of(new Reaction.OfBlock("t:b", Map.of("age", "7", "lit", "true"), false)), read("reaction",
                "{'format':1,'order':1,'gas':'t:up','with':[{'block':'t:b','state':{'age':7.0,'lit':true}}],'consume':1}").definitions().reactions().getFirst().with());
    }

    @Test
    void aRuleNeedsAPartnerOrACondition() {
        assertEquals(List.of("with: is missing, and so is when: the rule needs one of them"), faults("reaction", "{'format':1,'order':1,'gas':'t:up','consume':1}"));
    }

    @Test
    void aBlockMustHaveTheStateItIsGiven() {
        final String rule = "{'format':1,'order':1,'gas':'t:up','with':[{'block':'%s'}],'consume':0,'result':{'state':{'litt':true}}}";
        assertEquals(List.of("result.state: t:b cannot have litt=true"), faults("reaction", rule.formatted("t:b")));
        assertEquals(List.of(), faults("reaction", rule.formatted("#t:b")), "what a tag holds is not known yet");
    }

    @Test
    void aRefusedFileHoldsNoNames() {
        final DefinitionReader.Loaded l = DefinitionReader.read(Map.of("gas", Map.of(
                "t:a", json(UP.replace("'interval':2", "'interval':0")), "t:b", json(UP))), Map.of(), NAMES);
        assertEquals(List.of("t:b"), l.definitions().gases().stream().map(GasFile::id).toList());
    }

    @Test
    void oneMistakeIsToldOnce() {
        assertEquals(1, faults("gas", DOWN.replace("t:down_cloud", "t:d_cloud").replace("t:down'", "t:x'").replace("400", "'x'")).size());
        assertEquals(2, faults("mask", "{'format':1,'item':'t:mask','gases':['Bad','Worse']}").size());
    }

    @Test
    void theOrderIsTheFiles() {
        final String rule = "{'format':1,'order':%d,'gas':'t:up','when':['sky','always','day'],'consume':1}";
        final DefinitionReader.Loaded l = DefinitionReader.read(Map.of("gas", Map.of("t:up", json(UP)), "reaction", Map.of(
                "t:a", json(rule.formatted(30)), "t:c", json(rule.formatted(-5)), "t:b", json(rule.formatted(30)))), Map.of(), NAMES);
        assertEquals(List.of("t:c", "t:a", "t:b"), l.definitions().reactions().stream().map(Reaction::id).toList());
        assertEquals(List.of(Condition.ALWAYS, Condition.DAY, Condition.SKY), l.definitions().reactions().getFirst().when());
        assertEquals(1, l.warnings().size());
        assertTrue(l.warnings().getFirst().startsWith("reaction t:a and t:b have the same order, 30"), l.warnings().getFirst());
    }

    @Test
    void aForeignCloudWorksButIsTold() {
        final DefinitionReader.Loaded l = read("gas", UP.replace("t:up_cloud", "t:foreign").replace("t:up'", "t:x'"));
        assertEquals(3, l.definitions().gases().size());
        assertTrue(l.warnings().getFirst().endsWith("so it leaves them alone: t:zz"), l.warnings().toString());
    }
}
