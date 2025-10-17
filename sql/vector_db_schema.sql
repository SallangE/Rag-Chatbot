-- pgvector 차원 확인 방법 1
SELECT embedding_id, vector_dims(embedding) as dimension 
FROM langchain4j_embeddings 
LIMIT 1;

-- 각 문서의 앞부분 100자만 확인
SELECT 
    id,
    filename,
    LEFT(content, 100) as preview,
    status
FROM documents
ORDER BY id;

-- 각 문서별 실제 chunk 개수
SELECT 
    metadata->>'filename' as document,
    COUNT(*) as chunk_count
FROM langchain4j_embeddings
GROUP BY metadata->>'filename'
ORDER BY chunk_count DESC;

-- 각 chunk의 첫 100자와 마지막 100자 확인
SELECT 
    metadata->>'filename' as document,
    (metadata->>'chunk_index')::int as idx,
    LENGTH(text) as length,
    LEFT(text, 100) as start_text,
    RIGHT(text, 100) as end_text
FROM langchain4j_embeddings
WHERE metadata->>'filename' LIKE '%오목눈이%'
ORDER BY (metadata->>'chunk_index')::int;


SELECT 
    table_name,
    column_name,
    data_type
FROM information_schema.columns
WHERE table_name IN ('messages', 'query_logs')
AND column_name IN ('sources', 'metadata');

-- 1. 가장 많이 참조된 문서 TOP 5
SELECT 
    elem->>'filename' as document,
    COUNT(*) as reference_count
FROM messages,
     jsonb_array_elements(sources::jsonb) as elem
GROUP BY elem->>'filename'
ORDER BY reference_count DESC
LIMIT 5;

-- 평균 유사도 점수
SELECT 
    AVG((elem->>'score')::float) as avg_similarity_score
FROM messages,
     jsonb_array_elements(sources) as elem
WHERE elem->>'score' IS NOT NULL;