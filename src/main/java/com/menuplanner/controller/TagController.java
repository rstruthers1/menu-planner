package com.menuplanner.controller;

import com.menuplanner.domain.Tag;
import com.menuplanner.repository.TagRepository;
import com.menuplanner.security.AppUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagRepository tagRepository;

    public TagController(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    @GetMapping
    public List<String> getSuggestions(@RequestParam(defaultValue = "") String q,
                                       @AuthenticationPrincipal AppUserDetails userDetails) {
        return tagRepository.findForHouseholdWithQuery(userDetails.getHousehold(), q)
                .stream().map(Tag::getName).collect(Collectors.toList());
    }

    @GetMapping("/global")
    public List<Map<String, Object>> getGlobalTags() {
        return tagRepository.findByHouseholdIsNullOrderByName()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @PostMapping
    public Map<String, Object> addHouseholdTag(@RequestBody TagRequest req,
                                               @AuthenticationPrincipal AppUserDetails userDetails) {
        String name = req.name().trim();
        if (name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        if (tagRepository.findByNameIgnoreCaseAndHousehold(name, userDetails.getHousehold()).isPresent()
                || tagRepository.findByNameIgnoreCaseAndHouseholdIsNull(name).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "\"" + name + "\" already exists");
        }
        Tag tag = new Tag();
        tag.setName(name);
        tag.setHousehold(userDetails.getHousehold());
        return toResponse(tagRepository.save(tag));
    }

    @PostMapping("/global")
    public Map<String, Object> addGlobalTag(@RequestBody TagRequest req) {
        String name = req.name().trim();
        if (name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        if (tagRepository.findByNameIgnoreCaseAndHouseholdIsNull(name).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "\"" + name + "\" already in global list");
        }
        Tag tag = new Tag();
        tag.setName(name);
        tag.setHousehold(null);
        return toResponse(tagRepository.save(tag));
    }

    @DeleteMapping("/{id}")
    public void deleteTag(@PathVariable Long id,
                          @AuthenticationPrincipal AppUserDetails userDetails) {
        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean isGlobal = tag.getHousehold() == null;
        if (isGlobal && !userDetails.isAdmin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can delete global tags");
        }
        if (!isGlobal && !tag.getHousehold().getId().equals(userDetails.getHousehold().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete another household's tag");
        }
        tagRepository.deleteById(id);
    }

    private Map<String, Object> toResponse(Tag t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("name", t.getName());
        m.put("global", t.getHousehold() == null);
        return m;
    }

    record TagRequest(String name) {}
}
