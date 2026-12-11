-- TestPilot AI Initial Normalized Schema (16 Core Tables)

CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_projects_user_name UNIQUE (user_id, name)
);

CREATE TABLE project_versions (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_path VARCHAR(512) NOT NULL,
    zip_checksum VARCHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    file_count INTEGER NOT NULL DEFAULT 0,
    java_file_count INTEGER NOT NULL DEFAULT 0,
    build_tool VARCHAR(32) NOT NULL DEFAULT 'MAVEN',
    analysis_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_project_version UNIQUE (project_id, version_number)
);

CREATE TABLE source_files (
    id UUID PRIMARY KEY,
    version_id UUID NOT NULL REFERENCES project_versions(id) ON DELETE CASCADE,
    relative_path VARCHAR(512) NOT NULL,
    package_name VARCHAR(255),
    sha256_hash VARCHAR(64) NOT NULL,
    line_count INTEGER NOT NULL DEFAULT 0,
    is_test_file BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_version_relative_path UNIQUE (version_id, relative_path)
);

CREATE TABLE analyzed_classes (
    id UUID PRIMARY KEY,
    source_file_id UUID NOT NULL REFERENCES source_files(id) ON DELETE CASCADE,
    fqcn VARCHAR(512) NOT NULL,
    class_name VARCHAR(255) NOT NULL,
    package_name VARCHAR(255),
    kind VARCHAR(32) NOT NULL,
    dependencies_json TEXT NOT NULL DEFAULT '[]',
    method_count INTEGER NOT NULL DEFAULT 0,
    constructor_count INTEGER NOT NULL DEFAULT 0,
    total_complexity INTEGER NOT NULL DEFAULT 0,
    max_complexity INTEGER NOT NULL DEFAULT 0,
    risk_level VARCHAR(16) NOT NULL DEFAULT 'LOW',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE analyzed_methods (
    id UUID PRIMARY KEY,
    class_id UUID NOT NULL REFERENCES analyzed_classes(id) ON DELETE CASCADE,
    signature VARCHAR(1024) NOT NULL,
    method_name VARCHAR(255) NOT NULL,
    is_constructor BOOLEAN NOT NULL DEFAULT FALSE,
    return_type VARCHAR(255) NOT NULL,
    parameters_json TEXT NOT NULL DEFAULT '[]',
    modifiers_json TEXT NOT NULL DEFAULT '[]',
    throws_json TEXT NOT NULL DEFAULT '[]',
    method_calls_json TEXT NOT NULL DEFAULT '[]',
    cyclomatic_complexity INTEGER NOT NULL DEFAULT 1,
    branch_count INTEGER NOT NULL DEFAULT 0,
    loop_count INTEGER NOT NULL DEFAULT 0,
    exception_block_count INTEGER NOT NULL DEFAULT 0,
    risk_level VARCHAR(16) NOT NULL DEFAULT 'LOW',
    start_line INTEGER NOT NULL,
    end_line INTEGER NOT NULL
);

CREATE TABLE test_suites (
    id UUID PRIMARY KEY,
    version_id UUID NOT NULL REFERENCES project_versions(id) ON DELETE CASCADE,
    generation_mode VARCHAR(32) NOT NULL,
    target_class_fqcn VARCHAR(512) NOT NULL,
    test_class_name VARCHAR(255) NOT NULL,
    generated_file_path VARCHAR(512) NOT NULL,
    source_code TEXT NOT NULL,
    compiled BOOLEAN NOT NULL DEFAULT FALSE,
    compile_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE test_cases (
    id UUID PRIMARY KEY,
    suite_id UUID NOT NULL REFERENCES test_suites(id) ON DELETE CASCADE,
    target_method_id UUID REFERENCES analyzed_methods(id) ON DELETE SET NULL,
    test_name VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    generation_source VARCHAR(32) NOT NULL,
    expectation_type VARCHAR(32) NOT NULL,
    source_snippet TEXT NOT NULL,
    is_valid BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE test_executions (
    id UUID PRIMARY KEY,
    version_id UUID NOT NULL REFERENCES project_versions(id) ON DELETE CASCADE,
    triggered_by UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(32) NOT NULL,
    stage VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    run_coverage BOOLEAN NOT NULL DEFAULT TRUE,
    run_mutation BOOLEAN NOT NULL DEFAULT FALSE,
    container_name VARCHAR(128),
    total_tests INTEGER NOT NULL DEFAULT 0,
    passed_tests INTEGER NOT NULL DEFAULT 0,
    failed_tests INTEGER NOT NULL DEFAULT 0,
    error_tests INTEGER NOT NULL DEFAULT 0,
    skipped_tests INTEGER NOT NULL DEFAULT 0,
    exit_code INTEGER,
    duration_ms BIGINT,
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE test_results (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    test_case_id UUID REFERENCES test_cases(id) ON DELETE SET NULL,
    class_name VARCHAR(512) NOT NULL,
    method_name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    error_type VARCHAR(255),
    error_message TEXT,
    stack_trace TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE execution_logs (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    seq_no BIGINT NOT NULL,
    stream VARCHAR(16) NOT NULL,
    message TEXT NOT NULL,
    logged_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE coverage_reports (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    scope VARCHAR(16) NOT NULL,
    class_fqcn VARCHAR(512) NOT NULL,
    line_covered INTEGER NOT NULL DEFAULT 0,
    line_total INTEGER NOT NULL DEFAULT 0,
    branch_covered INTEGER NOT NULL DEFAULT 0,
    branch_total INTEGER NOT NULL DEFAULT 0,
    method_covered INTEGER NOT NULL DEFAULT 0,
    method_total INTEGER NOT NULL DEFAULT 0,
    class_covered INTEGER NOT NULL DEFAULT 0,
    class_total INTEGER NOT NULL DEFAULT 0,
    instruction_covered INTEGER NOT NULL DEFAULT 0,
    instruction_total INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE mutation_reports (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    total_mutations INTEGER NOT NULL DEFAULT 0,
    killed_mutations INTEGER NOT NULL DEFAULT 0,
    survived_mutations INTEGER NOT NULL DEFAULT 0,
    no_coverage_mutations INTEGER NOT NULL DEFAULT 0,
    timed_out_mutations INTEGER NOT NULL DEFAULT 0,
    mutation_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    surviving_mutants_json TEXT NOT NULL DEFAULT '[]',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE detected_issues (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    test_result_id UUID REFERENCES test_results(id) ON DELETE CASCADE,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    source_file VARCHAR(512),
    line_number INTEGER,
    expected_value TEXT,
    actual_value TEXT,
    explanation TEXT NOT NULL,
    suggested_fix TEXT NOT NULL,
    ai_generated BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE regression_reports (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    base_version_id UUID NOT NULL REFERENCES project_versions(id) ON DELETE CASCADE,
    target_version_id UUID NOT NULL REFERENCES project_versions(id) ON DELETE CASCADE,
    base_execution_id UUID REFERENCES test_executions(id) ON DELETE SET NULL,
    target_execution_id UUID REFERENCES test_executions(id) ON DELETE SET NULL,
    status VARCHAR(32) NOT NULL,
    modified_files_json TEXT NOT NULL DEFAULT '[]',
    added_methods_json TEXT NOT NULL DEFAULT '[]',
    deleted_methods_json TEXT NOT NULL DEFAULT '[]',
    modified_methods_json TEXT NOT NULL DEFAULT '[]',
    comparison_summary_json TEXT NOT NULL DEFAULT '{}',
    coverage_delta DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE generated_reports (
    id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(id) ON DELETE CASCADE,
    format VARCHAR(16) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(512) NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes for fast lookups and user-isolated queries
CREATE INDEX idx_projects_user_id ON projects(user_id);
CREATE INDEX idx_project_versions_project_id ON project_versions(project_id, version_number DESC);
CREATE INDEX idx_source_files_version_id ON source_files(version_id);
CREATE INDEX idx_analyzed_classes_source_file_id ON analyzed_classes(source_file_id);
CREATE INDEX idx_analyzed_methods_class_id ON analyzed_methods(class_id);
CREATE INDEX idx_test_suites_version_id ON test_suites(version_id);
CREATE INDEX idx_test_cases_suite_id ON test_cases(suite_id);
CREATE INDEX idx_test_executions_version_id ON test_executions(version_id, created_at DESC);
CREATE INDEX idx_test_executions_triggered_by ON test_executions(triggered_by);
CREATE INDEX idx_test_results_execution_id ON test_results(execution_id, status);
CREATE INDEX idx_execution_logs_execution_seq ON execution_logs(execution_id, seq_no);
CREATE INDEX idx_coverage_reports_execution_id ON coverage_reports(execution_id);
CREATE INDEX idx_mutation_reports_execution_id ON mutation_reports(execution_id);
CREATE INDEX idx_detected_issues_execution_id ON detected_issues(execution_id);
CREATE INDEX idx_regression_reports_project_id ON regression_reports(project_id, created_at DESC);
CREATE INDEX idx_generated_reports_execution_id ON generated_reports(execution_id);
