/*
 * This file is part of commodore, licensed under the MIT License.
 *
 *  Copyright (c) lucko (Luck) <luck@lucko.me>
 *  Copyright (c) contributors
 *
 *  Permission is hereby granted, free of charge, to any person obtaining a copy
 *  of this software and associated documentation files (the "Software"), to deal
 *  in the Software without restriction, including without limitation the rights
 *  to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 *  copies of the Software, and to permit persons to whom the Software is
 *  furnished to do so, subject to the following conditions:
 *
 *  The above copyright notice and this permission notice shall be included in all
 *  copies or substantial portions of the Software.
 *
 *  THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 *  IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 *  FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 *  AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 *  LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 *  OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 *  SOFTWARE.
 */

package me.lucko.commodore.file;

import com.mojang.brigadier.arguments.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class BrigadierArgumentTypeParserTest {

    private static final BrigadierArgumentTypeParser PARSER = BrigadierArgumentTypeParser.INSTANCE;

    /** Parses the type with the given name, reading any parameters from {@code params}. */
    private static ArgumentType<?> parse(String name, String params) throws ParseException {
        return PARSER.parse("brigadier", name, new Lexer(new StringReader(params + ";")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bool", "string", "integer", "long", "float", "double"})
    void canParseKnownTypes(String name) {
        assertTrue(PARSER.canParse("brigadier", name));
    }

    @ParameterizedTest
    @CsvSource({"brigadier,nope", "brigadier,Integer", "brigadier,", "minecraft,integer", "Brigadier,integer"})
    void cannotParseUnknownTypes(String namespace, String name) {
        assertFalse(PARSER.canParse(namespace, name == null ? "" : name));
    }

    @Test
    void boolType() throws ParseException {
        assertInstanceOf(BoolArgumentType.class, parse("bool", ""));
    }

    @ParameterizedTest
    @CsvSource({
            "single_word, SINGLE_WORD",
            "quotable_phrase, QUOTABLE_PHRASE",
            "greedy_phrase, GREEDY_PHRASE"
    })
    void stringTypes(String keyword, StringArgumentType.StringType expected) throws ParseException {
        StringArgumentType type = assertInstanceOf(StringArgumentType.class, parse("string", keyword));
        assertEquals(expected, type.getType());
    }

    @Test
    void stringRequiresKnownType() {
        assertThrows(ParseException.class, () -> parse("string", "bogus"));
    }

    @Test
    void stringRequiresTypeToken() {
        // next token is ';', not a string
        assertThrows(ParseException.class, () -> parse("string", ""));
    }

    @ParameterizedTest
    @CsvSource({
            "'', -2147483648, 2147483647",
            "5, 5, 2147483647",
            "-5 10, -5, 10",
            "min 10, -2147483648, 10",
            "0 max, 0, 2147483647"
    })
    void integerBounds(String params, int min, int max) throws ParseException {
        IntegerArgumentType type = assertInstanceOf(IntegerArgumentType.class, parse("integer", params));
        assertEquals(min, type.getMinimum());
        assertEquals(max, type.getMaximum());
    }

    @ParameterizedTest
    @CsvSource({
            "'', -9223372036854775808, 9223372036854775807",
            "5, 5, 9223372036854775807",
            "-5 10, -5, 10",
            "min 10, -9223372036854775808, 10",
            "0 max, 0, 9223372036854775807"
    })
    void longBounds(String params, long min, long max) throws ParseException {
        LongArgumentType type = assertInstanceOf(LongArgumentType.class, parse("long", params));
        assertEquals(min, type.getMinimum());
        assertEquals(max, type.getMaximum());
    }

    @ParameterizedTest
    @CsvSource({
            "'', -3.4028235E38, 3.4028235E38",
            "0.5, 0.5, 3.4028235E38",
            "-1.5 2.5, -1.5, 2.5",
            "min 1, -3.4028235E38, 1",
            "0 max, 0, 3.4028235E38"
    })
    void floatBounds(String params, float min, float max) throws ParseException {
        FloatArgumentType type = assertInstanceOf(FloatArgumentType.class, parse("float", params));
        assertEquals(min, type.getMinimum());
        assertEquals(max, type.getMaximum());
    }

    @ParameterizedTest
    @CsvSource({
            "'', -1.7976931348623157E308, 1.7976931348623157E308",
            "0.5, 0.5, 1.7976931348623157E308",
            "-1.5 2.5, -1.5, 2.5",
            "min 1, -1.7976931348623157E308, 1",
            "0 max, 0, 1.7976931348623157E308"
    })
    void doubleBounds(String params, double min, double max) throws ParseException {
        DoubleArgumentType type = assertInstanceOf(DoubleArgumentType.class, parse("double", params));
        assertEquals(min, type.getMinimum());
        assertEquals(max, type.getMaximum());
    }

    @ParameterizedTest
    @CsvSource({
            "integer, abc", "integer, 1.5", "integer, 99999999999",
            "long, abc", "long, 1.5",
            "float, abc", "double, abc"
    })
    void invalidNumbersFail(String type, String params) {
        assertThrows(ParseException.class, () -> parse(type, params));
    }

    @Test
    void invalidMaxFails() {
        assertThrows(ParseException.class, () -> parse("integer", "1 abc"));
    }
}
