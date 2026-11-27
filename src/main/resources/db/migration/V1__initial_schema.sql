CREATE TABLE courses (
    id UUID PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    course_code VARCHAR(40),
    description VARCHAR(1200),
    owner_id VARCHAR(240) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_courses_owner_created ON courses(owner_id, created_at);

CREATE TABLE materials (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL,
    owner_id VARCHAR(240) NOT NULL,
    filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(160) NOT NULL,
    size_bytes BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    error_message VARCHAR(1000),
    storage_key VARCHAR(80) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_materials_course_owner_created ON materials(course_id, owner_id, created_at);

CREATE TABLE content_chunks (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL,
    material_id UUID NOT NULL,
    owner_id VARCHAR(240) NOT NULL,
    source_location VARCHAR(400) NOT NULL,
    text TEXT NOT NULL
);
CREATE INDEX idx_content_chunks_course_owner ON content_chunks(course_id, owner_id);
CREATE INDEX idx_content_chunks_material_owner ON content_chunks(material_id, owner_id);

CREATE TABLE study_artifacts (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL,
    owner_id VARCHAR(240) NOT NULL,
    type VARCHAR(32) NOT NULL,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_artifacts_course_owner_created ON study_artifacts(course_id, owner_id, created_at);
