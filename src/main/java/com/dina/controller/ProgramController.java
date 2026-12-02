package com.dina.controller;

import com.dina.model.DegreeRequirements;
import com.dina.service.DegreeProgramService;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller exposing Operation 6: Retrieve degree requirements.
*/
@RestController
@RequestMapping("/programs")
public final class ProgramController {

    /** Service retrieving program requirements. */
    private final DegreeProgramService degreeProgramService;

    /**
     * Constructs ProgramController with injected service.
     *
     * @param degreeProgramService degree program service
     */
    public ProgramController(
            final DegreeProgramService degreeProgramService
    ) {
        this.degreeProgramService = degreeProgramService;
    }

    // -------------------------------------------------------------------------
    // [AI-Assisted: Claude Opus 5.5] Input validation and response type
    // The method below was written with AI assistance.
    // -------------------------------------------------------------------------

    /**
     * Retrieves degree requirements by program identifier.
     *
     * @param programId degree program identifier (e.g., CS_BS)
     * @param catalogYear optional catalog year; must be positive
     * @return degree requirements, 400 BAD_REQUEST for invalid input,
     *         or 404 NOT_FOUND if no applicable version exists
     */
    @GetMapping("/{programId}/requirements")
    public ResponseEntity<DegreeRequirements> getProgramRequirements(
            @PathVariable final String programId,
            @RequestParam(required = false) final Integer catalogYear
    ) {
        if (programId == null || programId.isBlank()
                || (catalogYear != null && catalogYear <= 0)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        final Optional<DegreeRequirements> optRequirements =
                degreeProgramService.getProgramRequirements(
                        programId, catalogYear);
        return optRequirements.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(
                        HttpStatus.NOT_FOUND).build());
    }
}
