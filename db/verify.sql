WITH checks AS (
 SELECT seq, previous_hash, lag(hash,1,'GENESIS') OVER (ORDER BY seq) AS expected_previous,
 hash, encode(digest(convert_to(jsonb_build_array(seq,extract(epoch from occurred_at),actor,operation,origin,outcome,previous_hash)::text,'UTF8'),'sha256'),'hex') AS expected_hash,
 row_number() OVER (ORDER BY seq) AS expected_seq FROM audit_event
)

SELECT count(*) AS events, count(*) FILTER (WHERE previous_hash<>expected_previous OR hash<>expected_hash OR seq<>expected_seq) AS invalid FROM checks;
