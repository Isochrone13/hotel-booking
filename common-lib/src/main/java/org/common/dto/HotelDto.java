package org.common.dto;

import lombok.Data;

@Data
public class HotelDto {
    private Long id;
    private String name;
    private String city;
    private String address;
}
