package com.menuplanner.controller;

import com.menuplanner.domain.Household;
import com.menuplanner.repository.HouseholdRepository;
import com.menuplanner.security.AppUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/household")
public class HouseholdController {

    private final HouseholdRepository householdRepository;

    public HouseholdController(HouseholdRepository householdRepository) {
        this.householdRepository = householdRepository;
    }

    @GetMapping("/rules")
    public Map<String, String> getRules(@AuthenticationPrincipal AppUserDetails userDetails) {
        String rules = userDetails.getHousehold().getPlanningRules();
        return Map.of("rules", rules != null ? rules : "");
    }

    @PutMapping("/rules")
    public Map<String, String> setRules(@RequestBody Map<String, String> body,
                                        @AuthenticationPrincipal AppUserDetails userDetails) {
        Household household = userDetails.getHousehold();
        String rules = body.getOrDefault("rules", "");
        household.setPlanningRules(rules == null || rules.isBlank() ? null : rules.trim());
        householdRepository.save(household);
        return getRules(userDetails);
    }
}
