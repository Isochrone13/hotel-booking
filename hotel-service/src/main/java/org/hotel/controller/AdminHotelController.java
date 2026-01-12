package org.hotel.controller;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.common.dto.HotelDto;
import org.common.dto.RoomDto;
import org.common.exception.BadRequestException;
import org.common.exception.NotFoundException;
import org.hotel.domain.Hotel;
import org.hotel.domain.Room;
import org.hotel.repository.HotelRepository;
import org.hotel.repository.RoomRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Method;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class AdminHotelController {

    private final HotelRepository hotelRepo;
    private final RoomRepository roomRepo;

    @PostMapping("/hotels")
    @ResponseStatus(HttpStatus.CREATED)
    public HotelDto createHotel(@Valid @RequestBody ObjectNode body) {
        String name = requireText(body, "name");
        String address = requireText(body, "address");
        String city = textOrNull(body, "city"); // optional

        Hotel.HotelBuilder b = Hotel.builder()
                .name(name)
                .address(address);

        // city — если поле реально есть в entity/builder, установим. Если нет — просто игнор.
        if (city != null) {
            invokeIfExists(b, "city", city);
        }

        Hotel saved = hotelRepo.save(b.build());

        HotelDto dto = new HotelDto();
        dto.setId(saved.getId());
        dto.setName(saved.getName());
        dto.setAddress(saved.getAddress());
        return dto;
    }

    @PostMapping("/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomDto createRoom(@Valid @RequestBody ObjectNode body) {
        Long hotelId = requireLong(body, "hotelId");
        String numberRaw = requireText(body, "number"); // может прийти "101" или "R-101"
        Boolean available = boolOrNull(body, "available"); // optional

        Hotel hotel = hotelRepo.findById(hotelId)
                .orElseThrow(() -> new NotFoundException("Hotel not found: " + hotelId));

        Room.RoomBuilder b = Room.builder()
                .hotel(hotel);

        // available: если не задано — true
        invokeIfExists(b, "available", (available != null ? available : Boolean.TRUE));

        // timesBooked: если есть поле — ставим 0
        invokeIfExistsNumber(b, "timesBooked", 0L);

        // number: пытаемся установить как String, иначе как Integer/Long (вытаскивая цифры)
        if (!invokeIfExists(b, "number", numberRaw)) {
            Long num = parseDigits(numberRaw);
            boolean ok = invokeIfExistsNumber(b, "number", num);
            if (!ok) {
                // если в сущности вообще нет number(...) (маловероятно)
                throw new BadRequestException("Room.number is not supported by entity/builder");
            }
        }

        Room saved = roomRepo.save(b.build());

        RoomDto dto = new RoomDto();
        dto.setId(saved.getId());
        dto.setHotelId(saved.getHotel().getId());
        dto.setNumber(saved.getNumber());
        dto.setAvailable(saved.getAvailable());
        dto.setTimesBooked(Math.toIntExact(saved.getTimesBooked()));
        return dto;
    }

    // ---------------- helpers ----------------

    private static String requireText(ObjectNode body, String field) {
        String v = textOrNull(body, field);
        if (v == null || v.isBlank()) throw new BadRequestException(field + " is required");
        return v.trim();
    }

    private static String textOrNull(ObjectNode body, String field) {
        if (body == null || !body.has(field) || body.get(field).isNull()) return null;
        String v = body.get(field).asText(null);
        return (v == null) ? null : v;
    }

    private static Long requireLong(ObjectNode body, String field) {
        if (body == null || !body.has(field) || body.get(field).isNull()) {
            throw new BadRequestException(field + " is required");
        }
        try {
            return body.get(field).asLong();
        } catch (Exception e) {
            throw new BadRequestException(field + " must be a number");
        }
    }

    private static Boolean boolOrNull(ObjectNode body, String field) {
        if (body == null || !body.has(field) || body.get(field).isNull()) return null;
        return body.get(field).asBoolean();
    }

    private static Long parseDigits(String raw) {
        String digits = raw.replaceAll("\\D+", "");
        if (digits.isEmpty()) {
            throw new BadRequestException("number must contain digits (got: " + raw + ")");
        }
        return Long.parseLong(digits);
    }

    private static boolean invokeIfExists(Object builder, String method, String arg) {
        try {
            Method m = builder.getClass().getMethod(method, String.class);
            m.invoke(builder, arg);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean invokeIfExists(Object builder, String method, Boolean arg) {
        try {
            Method m = builder.getClass().getMethod(method, Boolean.class);
            m.invoke(builder, arg);
            return true;
        } catch (NoSuchMethodException e1) {
            try {
                Method m = builder.getClass().getMethod(method, boolean.class);
                m.invoke(builder, arg != null && arg);
                return true;
            } catch (NoSuchMethodException e2) {
                return false;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean invokeIfExistsNumber(Object builder, String method, Long arg) {
        try {
            Method m = builder.getClass().getMethod(method, Long.class);
            m.invoke(builder, arg);
            return true;
        } catch (NoSuchMethodException e1) {
            try {
                Method m = builder.getClass().getMethod(method, long.class);
                m.invoke(builder, arg);
                return true;
            } catch (NoSuchMethodException e2) {
                try {
                    Method m = builder.getClass().getMethod(method, Integer.class);
                    m.invoke(builder, arg.intValue());
                    return true;
                } catch (NoSuchMethodException e3) {
                    try {
                        Method m = builder.getClass().getMethod(method, int.class);
                        m.invoke(builder, arg.intValue());
                        return true;
                    } catch (NoSuchMethodException e4) {
                        return false;
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
