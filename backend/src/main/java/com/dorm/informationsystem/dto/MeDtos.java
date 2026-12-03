package com.dorm.informationsystem.dto;

import com.dorm.informationsystem.dto.ContractDtos.ContractResponse;

import java.util.List;

public class MeDtos {

    public record MyContract(ContractResponse contract, List<String> roommates) {}
}