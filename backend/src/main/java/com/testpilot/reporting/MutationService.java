package com.testpilot.reporting;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.execution.TestExecutionEntity;
import com.testpilot.execution.TestExecutionRepository;
import com.testpilot.reporting.dto.MutationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class MutationService {

    private static final Logger log = LoggerFactory.getLogger(MutationService.class);

    private final MutationReportRepository mutationRepository;
    private final TestExecutionRepository executionRepository;
    private final PitReportParser parser;
    private final ObjectMapper objectMapper;

    public MutationService(
            MutationReportRepository mutationRepository,
            TestExecutionRepository executionRepository,
            PitReportParser parser,
            ObjectMapper objectMapper
    ) {
        this.mutationRepository = mutationRepository;
        this.executionRepository = executionRepository;
        this.parser = parser;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void parseAndStore(UUID executionId, Path mutationsXml) {
        PitReportParser.MutationSummary summary = parser.parse(mutationsXml);
        if (summary == null) {
            return;
        }
        mutationRepository.deleteByExecutionId(executionId);

        TestExecutionEntity reference = executionRepository.findById(executionId)
                .orElseThrow(() -> new IllegalStateException("Execution not found: " + executionId));

        MutationReportEntity entity = new MutationReportEntity();
        entity.setExecution(reference);
        entity.setTotalMutations(summary.totalMutations());
        entity.setKilledMutations(summary.killedMutations());
        entity.setSurvivedMutations(summary.survivedMutations());
        entity.setNoCoverageMutations(summary.noCoverageMutations());
        entity.setTimedOutMutations(summary.timedOutMutations());
        entity.setMutationScore(summary.mutationScore());
        entity.setSurvivingMutantsJson(writeJson(summary.mutants()));
        mutationRepository.save(entity);

        log.info("Stored mutation report for execution {}: {} mutations, score {}",
                executionId, summary.totalMutations(), summary.mutationScore());
    }

    @Transactional(readOnly = true)
    public MutationResponse getMutation(UUID userId, UUID executionId) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        // The execution exists but produced no mutation report (for example,
        // mutation testing was disabled). Treat that as an empty state rather
        // than a missing resource so clients do not surface a 404.
        MutationReportEntity entity = mutationRepository.findByExecutionId(executionId).orElse(null);
        if (entity == null) {
            return null;
        }

        List<PitReportParser.Mutant> allMutants = readMutants(entity.getSurvivingMutantsJson());
        List<MutationResponse.Mutant> survivingMutants = allMutants.stream()
                .filter(m -> !"KILLED".equals(m.status()))
                .map(m -> new MutationResponse.Mutant(
                        m.id(), m.className(), m.method(), m.mutator(), m.line(), m.description(), m.status()))
                .toList();

        List<MutationResponse.MutatorStat> stats = parser.buildMutatorStats(allMutants).stream()
                .map(s -> new MutationResponse.MutatorStat(s.mutator(), s.total(), s.killed(), s.survived()))
                .toList();

        return new MutationResponse(
                executionId,
                entity.getTotalMutations(),
                entity.getKilledMutations(),
                entity.getSurvivedMutations(),
                entity.getNoCoverageMutations(),
                entity.getTimedOutMutations(),
                entity.getMutationScore(),
                survivingMutants,
                stats);
    }

    private String writeJson(List<PitReportParser.Mutant> mutants) {
        try {
            return objectMapper.writeValueAsString(mutants);
        } catch (Exception ex) {
            log.warn("Failed to serialize mutants: {}", ex.getMessage());
            return "[]";
        }
    }

    private List<PitReportParser.Mutant> readMutants(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<PitReportParser.Mutant>>() { });
        } catch (Exception ex) {
            log.warn("Failed to deserialize mutants: {}", ex.getMessage());
            return List.of();
        }
    }
}
