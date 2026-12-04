-- Disconnected General core schema version 1. Apply manually only after independent review.
-- No legacy table alteration, default datasource, writer integration or capability promotion.
CREATE TABLE general_anchor (
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 schemaVersion INT NOT NULL, state VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 sequence BIGINT NOT NULL, catalogHash BINARY(32) NOT NULL,
 sourceKind VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 sourceHash BINARY(32) NOT NULL, rawSource MEDIUMBLOB NOT NULL,
 migrationOperation VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 migrationPreparation VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 importedCount INT NOT NULL,
 PRIMARY KEY(playerId)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE plant_soldier_general (
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 schemaVersion INT NOT NULL, sequence BIGINT NOT NULL, payload MEDIUMBLOB NOT NULL,
 payloadHash BINARY(32) NOT NULL,
 PRIMARY KEY(playerId), FOREIGN KEY(playerId) REFERENCES general_anchor(playerId)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE general_receipt (
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 soldierType INT NOT NULL, requestId VARBINARY(64) NOT NULL, fingerprint VARBINARY(96) NOT NULL,
 action VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 expectedRevision BIGINT NOT NULL, currentCfgId INT NOT NULL, count INT NOT NULL,
 resultRevision BIGINT NOT NULL, origin VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 result MEDIUMBLOB NULL, resultHash BINARY(32) NULL,
 PRIMARY KEY(playerId,soldierType,requestId), FOREIGN KEY(playerId) REFERENCES general_anchor(playerId)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE general_participant_fence (
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 tableCode VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 rowKey VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 incarnation VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 owner VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 epoch BIGINT NOT NULL, committedSeq BIGINT NOT NULL, minEpoch BIGINT NOT NULL, minSequence BIGINT NOT NULL,
 lifecycle VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 activePreparation VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 imageHash BINARY(32) NOT NULL,
 PRIMARY KEY(playerId,tableCode,rowKey,incarnation)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE general_prepared (
 id VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 operationKind VARCHAR(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 operationId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 commandHash BINARY(32) NOT NULL, catalogHash BINARY(32) NOT NULL,
 payload MEDIUMBLOB NOT NULL, payloadHash BINARY(32) NOT NULL,
 status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 terminalSoldier INT NULL, terminalRequest VARBINARY(64) NULL,
 terminalMigration VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
 PRIMARY KEY(id), KEY playerId_index(playerId)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE general_outbox (
 playerId VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
 sequence BIGINT NOT NULL, eventKind VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 soldierType INT NOT NULL, requestId VARBINARY(64) NOT NULL,
 payload MEDIUMBLOB NOT NULL, payloadHash BINARY(32) NOT NULL, delivered INT NOT NULL,
 PRIMARY KEY(playerId,sequence,eventKind), FOREIGN KEY(playerId) REFERENCES general_anchor(playerId)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
