-- Only the isolated synthetic source, after the two UI fixtures have succeeded.
START TRANSACTION;
SET @actor=UNHEX(REPLACE(UUID(),'-',''));
SET @auction=(SELECT id FROM auctions ORDER BY id LIMIT 1);
SET @round=UUID_TO_BIN(UUID());
SET @bidder=UUID_TO_BIN(UUID());
INSERT INTO rounds (id,created_at,created_by,link,state,number,auction_id)
VALUES (@round,NOW(),@actor,'synthetic','Opened',1,@auction);
INSERT INTO bidders (id,created_at,created_by,username,type_id,webling_id,number_of_shares)
SELECT @bidder,NOW(),@actor,'bidder@example.invalid',type_id,0,1 FROM auctions WHERE id=@auction;
INSERT INTO bid_rounds (id,bidder_id,auction_id,round_id,amount)
VALUES (UUID_TO_BIN(UUID()),@bidder,@auction,@round,87.50);

SET @mandate=(SELECT id FROM sepa_mandates ORDER BY id LIMIT 1);
SET @collection=(SELECT id FROM sepa_collections ORDER BY id LIMIT 1);
SET @first=UUID_TO_BIN(UUID());
SET @next=UUID_TO_BIN(UUID());
INSERT INTO sepa_payments (id,created_at,created_by,mandate_id,collection_id,amount,execution_date,sequence_type,status,end_to_end_id)
VALUES (@first,NOW(),@actor,@mandate,@collection,87.50,'2030-01-15','FRST','CREATED','synthetic-first'),
       (@next,NOW(),@actor,@mandate,@collection,92.75,'2030-02-15','RCUR','CREATED','synthetic-next');
INSERT INTO sepa_payment_links (id,created_at,created_by,predecessor_id,successor_id,kind)
VALUES (UUID_TO_BIN(UUID()),NOW(),@actor,@first,@next,'NEXT_PERIOD');
COMMIT;
