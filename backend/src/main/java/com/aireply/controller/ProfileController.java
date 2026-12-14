package com.aireply.controller;

import com.aireply.dto.*;
import com.aireply.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public List<ProfileResponse> listProfiles() {
        return profileService.listProfiles();
    }

    @GetMapping("/{id}")
    public ProfileResponse getProfile(@PathVariable Long id) {
        return profileService.getProfile(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileResponse createProfile(@Valid @RequestBody ProfileRequest request) {
        return profileService.createProfile(request);
    }

    @PutMapping("/{id}")
    public ProfileResponse updateProfile(@PathVariable Long id, @Valid @RequestBody ProfileRequest request) {
        return profileService.updateProfile(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable Long id) {
        profileService.deleteProfile(id);
    }

    @GetMapping("/{id}/knowledge")
    public List<KnowledgeEntryResponse> listKnowledge(@PathVariable Long id) {
        return profileService.listKnowledge(id);
    }

    @PostMapping("/{id}/knowledge")
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeEntryResponse addKnowledge(@PathVariable Long id, @Valid @RequestBody KnowledgeEntryRequest request) {
        return profileService.addKnowledge(id, request);
    }

    @PutMapping("/{id}/knowledge/{entryId}")
    public KnowledgeEntryResponse updateKnowledge(
            @PathVariable Long id,
            @PathVariable Long entryId,
            @Valid @RequestBody KnowledgeEntryRequest request
    ) {
        return profileService.updateKnowledge(id, entryId, request);
    }

    @DeleteMapping("/{id}/knowledge/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteKnowledge(@PathVariable Long id, @PathVariable Long entryId) {
        profileService.deleteKnowledge(id, entryId);
    }

    @GetMapping("/{id}/export")
    public ProfileBundleDto exportBundle(@PathVariable Long id) {
        return profileService.exportBundle(id);
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileResponse importBundle(@Valid @RequestBody ProfileBundleDto bundle) {
        return profileService.importBundle(bundle);
    }
}
