package com.example.studenttaskmanager;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TaskCodecTest {
    @Test
    void roundTripsFullTaskIncludingSpecialCharactersAndUtf8() {
        Task original = new Task(
                UUID.fromString("11111111-1111-4111-8111-111111111111"),
                "Review Schrödinger notes\tPart 1\\2\nFocus on proofs",
                "PHY\\202",
                LocalDate.of(2027, 4, 20),
                Priority.HIGH,
                true,
                Instant.parse("2027-02-01T12:34:56Z")
        );

        String encoded = TaskCodec.encode(original);
        Task decoded = TaskCodec.decode(encoded);
        assertEquals(original, decoded);
    }

    @Test
    void roundTripsTaskWithoutOptionalFields() {
        Task original = new Task(
                UUID.fromString("22222222-2222-4222-8222-222222222222"),
                "Clean up project repository",
                "",
                null,
                Priority.LOW,
                false,
                Instant.parse("2027-02-02T09:00:00Z")
        );

        Task decoded = TaskCodec.decode(TaskCodec.encode(original));
        assertEquals(original, decoded);
        assertNull(decoded.getDueDate());
        assertEquals("", decoded.getCourse());
    }

    @Test
    void rejectsMalformedRecords() {
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(""));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode("only\tthree\tfields"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "not-a-uuid\tfalse\tHIGH\t2027-02-12\tCS201\t2027-02-01T09:00:00Z\tTask"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tyes\tHIGH\t2027-02-12\tCS201\t2027-02-01T09:00:00Z\tTask"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tfalse\tCRITICAL\t2027-02-12\tCS201\t2027-02-01T09:00:00Z\tTask"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tfalse\tHIGH\t2027-99-99\tCS201\t2027-02-01T09:00:00Z\tTask"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tfalse\tHIGH\t\tCS201\tnot-an-instant\tTask"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tfalse\tHIGH\t\tCS201\t2027-02-01T09:00:00Z\tBad\\escape"));
        assertThrows(IllegalArgumentException.class, () -> TaskCodec.decode(
                "11111111-1111-4111-8111-111111111111\tfalse\tHIGH\t\tCS201\t2027-02-01T09:00:00Z\tTrailing\\"));
    }

    @Test
    void decodesLegacyPlainTextLine() {
        Task legacy = TaskCodec.decodeLegacyLine("  Prepare seminar slides  ");
        assertEquals("Prepare seminar slides", legacy.getDescription());
        assertEquals(Priority.MEDIUM, legacy.getPriority());
    }
}
