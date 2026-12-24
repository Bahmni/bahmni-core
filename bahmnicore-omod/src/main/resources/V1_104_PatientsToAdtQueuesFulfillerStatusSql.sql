-- BAH-5066: emrapi.sqlSearch.patientsToAdmit/patientsToDischarge/patientsToTransfer now honour
-- orders.fulfiller_status and dedupe to one row per patient identifier.

DELETE FROM global_property
WHERE property IN (
  'emrapi.sqlSearch.patientsToAdmit',
  'emrapi.sqlSearch.patientsToDischarge',
  'emrapi.sqlSearch.patientsToTransfer'
);

INSERT INTO global_property (property, property_value, description, uuid)
VALUES (
  'emrapi.sqlSearch.patientsToAdmit',
  'select name, identifier, uuid, activeVisitUuid from (
  select combined.*, row_number() over (partition by identifier order by sortDate desc) as rn from (
  select concat(pn.given_name,'' '', ifnull(pn.family_name,'''')) as name,
        pi.identifier as identifier,
        concat("", p.uuid) as uuid,
        concat("", v.uuid) as activeVisitUuid,
        o.obs_datetime as sortDate
        from visit v
        join person_name pn on v.patient_id = pn.person_id and pn.voided = 0 AND v.voided = 0
        join patient_identifier pi on v.patient_id = pi.patient_id and pi.voided = 0
        join patient_identifier_type pit on pi.identifier_type = pit.patient_identifier_type_id
        join global_property gp on gp.property="bahmni.primaryIdentifierType" and gp.property_value=pit.uuid
        join person p on v.patient_id = p.person_id
        join encounter e on v.visit_id = e.visit_id and e.voided = 0
        join obs o on e.encounter_id = o.encounter_id and o.voided = 0
        join concept c on o.value_coded = c.concept_id
        join concept_name cn on c.concept_id = cn.concept_id and cn.concept_name_type = "FULLY_SPECIFIED" and cn.voided = 0
        join location l on l.uuid=${visit_location_uuid} and v.location_id = l.location_id
        where v.date_stopped is null and cn.name in (''Admit Patient'', ''Undo Discharge'') and not exists (
          select 1 from encounter ae
          join encounter_type aet on ae.encounter_type = aet.encounter_type_id
          where ae.visit_id = v.visit_id and ae.voided = 0
            and aet.name in (''ADMISSION'', ''DISCHARGE'')
            and ae.encounter_datetime > o.obs_datetime
        )

  union

  select concat(pn2.given_name,'' '', ifnull(pn2.family_name,'''')) as name,
        pi2.identifier as identifier,
        concat("", p2.uuid) as uuid,
        concat("", v2.uuid) as activeVisitUuid,
        ifnull(ord.date_activated, ord.date_created) as sortDate
        from orders ord
        join order_type ot on ord.order_type_id = ot.order_type_id
        join concept c2 on ord.concept_id = c2.concept_id
        join concept_name cn2 on c2.concept_id = cn2.concept_id and cn2.concept_name_type = "FULLY_SPECIFIED" and cn2.voided = 0
        join encounter e2 on ord.encounter_id = e2.encounter_id
        join visit v2 on e2.visit_id = v2.visit_id
        join person p2 on v2.patient_id = p2.person_id
        join person_name pn2 on p2.person_id = pn2.person_id and pn2.voided = 0
        join patient_identifier pi2 on v2.patient_id = pi2.patient_id and pi2.voided = 0
        join patient_identifier_type pit2 on pi2.identifier_type = pit2.patient_identifier_type_id
        join global_property gp2 on gp2.property="bahmni.primaryIdentifierType" and gp2.property_value=pit2.uuid
        join location l2 on l2.uuid=${visit_location_uuid} and v2.location_id = l2.location_id
        where ot.name = ''ADT Order'' and cn2.name in (''Admit Patient'', ''Undo Discharge'') and ord.voided = 0 and v2.voided = 0
          AND ord.order_action <> ''DISCONTINUE'' AND ord.date_stopped IS NULL
          AND ifnull(ord.fulfiller_status, '''') <> ''COMPLETED''
          AND (ord.auto_expire_date IS NULL OR ord.auto_expire_date > now())
          and (
            v2.date_stopped is null
            or (ord.scheduled_date is not null and date(ord.scheduled_date) >= date_sub(current_date(), interval (ifnull((select cast(gp3.property_value as signed) from global_property gp3 where gp3.property = ''bahmni.admitOrder.visibilityWindowDays''), 1) - 1) day))
          )
          and not exists (
            select 1 from encounter ae2
            join visit ve2 on ve2.visit_id = ae2.visit_id
            join encounter_type aet2 on ae2.encounter_type = aet2.encounter_type_id
            where ve2.patient_id = v2.patient_id and ae2.voided = 0
              and aet2.name in (''ADMISSION'', ''DISCHARGE'')
              and ae2.encounter_datetime > ifnull(ord.date_activated, ord.date_created)
              and (ve2.visit_id = v2.visit_id or ve2.voided = 1 or ve2.date_stopped is not null)
          )
          and not (cn2.name = ''Undo Discharge'' and exists (
            select 1 from encounter ve
            join encounter_type vet on ve.encounter_type = vet.encounter_type_id
            where ve.visit_id = v2.visit_id and ve.voided = 1 and vet.name = ''DISCHARGE''
              and ve.date_voided > ifnull(ord.date_activated, ord.date_created)
          ))
          and not exists (
            select 1 from orders ord_later
            join order_type ot_later on ord_later.order_type_id = ot_later.order_type_id
            join concept c_later on ord_later.concept_id = c_later.concept_id
            join concept_name cn_later on c_later.concept_id = cn_later.concept_id and cn_later.concept_name_type = "FULLY_SPECIFIED" and cn_later.voided = 0
            join encounter e_later on ord_later.encounter_id = e_later.encounter_id
            join visit v_later on e_later.visit_id = v_later.visit_id
            where v_later.patient_id = v2.patient_id and ord_later.voided = 0
              and ord_later.order_action <> ''DISCONTINUE'' and ord_later.date_stopped is null
              and ot_later.name = ''ADT Order''
              and cn_later.name in (''Admit Patient'', ''Undo Discharge'', ''Discharge Patient'')
              and v_later.location_id = v2.location_id
              and (ifnull(ord_later.fulfiller_status, '''') = ''COMPLETED'' or ord_later.auto_expire_date is null or ord_later.auto_expire_date > now())
              and ifnull(ord_later.date_activated, ord_later.date_created) > ifnull(ord.date_activated, ord.date_created)
          )
) combined
) deduped where rn = 1',
  'Sql query to get list of patients to be admitted (observation-based legacy or ADT order-based); excludes orders already fulfilled and keeps only the most recent qualifying row per patient identifier',
  uuid()
);

INSERT INTO global_property (property, property_value, description, uuid)
VALUES (
  'emrapi.sqlSearch.patientsToDischarge',
  'SELECT name, identifier, uuid, activeVisitUuid, hasBeenAdmitted FROM (
  SELECT combined.*, row_number() over (partition by identifier order by sortDate desc) as rn FROM (
  SELECT
          concat(pn.given_name, '' '', ifnull(pn.family_name,'''')) AS name,
          pi.identifier AS identifier,
          concat("", p.uuid) AS uuid,
          concat("", v.uuid) AS activeVisitUuid,
          IF(va.value_reference = "Admitted", "true", "false") as hasBeenAdmitted,
          o.obs_datetime as sortDate
        FROM visit v
        INNER JOIN person_name pn ON v.patient_id = pn.person_id and pn.voided is FALSE
        INNER JOIN patient_identifier pi ON v.patient_id = pi.patient_id and pi.voided is FALSE
        INNER JOIN patient_identifier_type pit on pi.identifier_type = pit.patient_identifier_type_id
        INNER JOIN global_property gp on gp.property="bahmni.primaryIdentifierType" and gp.property_value=pit.uuid
        INNER JOIN person p ON v.patient_id = p.person_id
        Inner Join (SELECT DISTINCT v.visit_id
          FROM encounter en
          INNER JOIN visit v ON v.visit_id = en.visit_id AND en.voided = 0 AND en.encounter_type =
            (SELECT encounter_type_id
              FROM encounter_type
            WHERE name = "ADMISSION")) v1 on v1.visit_id = v.visit_id
        INNER JOIN encounter e ON v.visit_id = e.visit_id AND e.voided = 0
        INNER JOIN obs o ON e.encounter_id = o.encounter_id
        INNER JOIN concept_name cn ON o.value_coded = cn.concept_id AND cn.concept_name_type = "FULLY_SPECIFIED" AND cn.voided is FALSE
        JOIN location l on l.uuid=${visit_location_uuid} and v.location_id = l.location_id
        left outer join visit_attribute va on va.visit_id = v.visit_id and va.attribute_type_id =
          (select visit_attribute_type_id from visit_attribute_type where name="Admission Status") and va.voided = 0
        LEFT OUTER JOIN encounter e1 ON e1.visit_id = v.visit_id AND e1.encounter_type = (
          SELECT encounter_type_id
            FROM encounter_type
          WHERE name = "DISCHARGE") AND e1.voided is FALSE
        WHERE v.date_stopped IS NULL AND v.voided = 0 AND o.voided = 0 AND cn.name = "Discharge Patient" AND e1.encounter_id IS NULL

  UNION

  SELECT
          concat(pn2.given_name, '' '', ifnull(pn2.family_name,'''')) AS name,
          pi2.identifier AS identifier,
          concat("", p2.uuid) AS uuid,
          concat("", v2.uuid) AS activeVisitUuid,
          IF(va2.value_reference = "Admitted", "true", "false") as hasBeenAdmitted,
          ifnull(ord.date_activated, ord.date_created) as sortDate
        FROM orders ord
        JOIN order_type ot ON ord.order_type_id = ot.order_type_id
        JOIN concept c2 ON ord.concept_id = c2.concept_id
        JOIN concept_name cn2 ON c2.concept_id = cn2.concept_id AND cn2.concept_name_type = "FULLY_SPECIFIED" AND cn2.voided is FALSE
        JOIN encounter e2 ON ord.encounter_id = e2.encounter_id
        JOIN visit v2 ON e2.visit_id = v2.visit_id
        JOIN person p2 ON v2.patient_id = p2.person_id
        JOIN person_name pn2 ON p2.person_id = pn2.person_id AND pn2.voided = 0
        JOIN patient_identifier pi2 ON v2.patient_id = pi2.patient_id AND pi2.voided is FALSE
        JOIN patient_identifier_type pit2 ON pi2.identifier_type = pit2.patient_identifier_type_id
        JOIN global_property gp2 ON gp2.property="bahmni.primaryIdentifierType" and gp2.property_value=pit2.uuid
        JOIN location l2 ON l2.uuid=${visit_location_uuid} and v2.location_id = l2.location_id
        left outer join visit_attribute va2 on va2.visit_id = v2.visit_id and va2.attribute_type_id =
          (select visit_attribute_type_id from visit_attribute_type where name="Admission Status") and va2.voided = 0
        Inner Join (SELECT DISTINCT v.visit_id
          FROM encounter en
          INNER JOIN visit v ON v.visit_id = en.visit_id AND en.voided = 0 AND en.encounter_type =
            (SELECT encounter_type_id
              FROM encounter_type
            WHERE name = "ADMISSION")) v3 on v3.visit_id = v2.visit_id
        WHERE ot.name = ''ADT Order'' AND cn2.name = ''Discharge Patient'' AND ord.voided = 0
          AND ord.order_action <> ''DISCONTINUE'' AND ord.date_stopped IS NULL
          AND ifnull(ord.fulfiller_status, '''') <> ''COMPLETED''
          AND (ord.auto_expire_date IS NULL OR ord.auto_expire_date > now())
          AND v2.date_stopped IS NULL AND v2.voided = 0
          AND NOT EXISTS (
            SELECT 1 FROM encounter ae2
            JOIN encounter_type aet2 ON ae2.encounter_type = aet2.encounter_type_id
            WHERE ae2.visit_id = v2.visit_id AND ae2.voided = 0
              AND aet2.name = ''DISCHARGE''
              AND ae2.encounter_datetime > ifnull(ord.date_activated, ord.date_created)
          )
          AND NOT EXISTS (
            SELECT 1 FROM orders ord_later
            JOIN order_type ot_later ON ord_later.order_type_id = ot_later.order_type_id
            JOIN concept_name cn_later ON ord_later.concept_id = cn_later.concept_id AND cn_later.concept_name_type = "FULLY_SPECIFIED" AND cn_later.voided is FALSE
            JOIN encounter e_later ON ord_later.encounter_id = e_later.encounter_id
            WHERE e_later.visit_id = v2.visit_id AND ord_later.voided = 0
              AND ord_later.order_action <> ''DISCONTINUE'' AND ord_later.date_stopped IS NULL
              AND ot_later.name = ''ADT Order''
              AND cn_later.name IN (''Admit Patient'', ''Undo Discharge'')
              AND (ifnull(ord_later.fulfiller_status, '''') = ''COMPLETED'' or ord_later.auto_expire_date is null or ord_later.auto_expire_date > now())
              AND ifnull(ord_later.date_activated, ord_later.date_created) > ifnull(ord.date_activated, ord.date_created)
          )
) combined
) deduped WHERE rn = 1',
  'Sql query to get list of patients to discharge (observation-based legacy or ADT order-based); excludes orders already fulfilled and keeps only the most recent qualifying row per patient identifier',
  uuid()
);

INSERT INTO global_property (property, property_value, description, uuid)
VALUES (
  'emrapi.sqlSearch.patientsToTransfer',
  'SELECT name, identifier, uuid, activeVisitUuid, hasBeenAdmitted FROM (
  SELECT combined.*, row_number() over (partition by identifier order by sortDate desc) as rn FROM (
  SELECT
          concat(pn.given_name, '' '', ifnull(pn.family_name,'''')) AS name,
          pi.identifier AS identifier,
          concat("", p.uuid) AS uuid,
          concat("", v.uuid) AS activeVisitUuid,
          IF(va.value_reference = "Admitted", "true", "false") as hasBeenAdmitted,
          o.obs_datetime as sortDate
        FROM visit v
        INNER JOIN person_name pn ON v.patient_id = pn.person_id and pn.voided is FALSE
        INNER JOIN patient_identifier pi ON v.patient_id = pi.patient_id and pi.voided is FALSE
        INNER JOIN patient_identifier_type pit on pi.identifier_type = pit.patient_identifier_type_id
        INNER JOIN global_property gp on gp.property="bahmni.primaryIdentifierType" and gp.property_value=pit.uuid
        INNER JOIN person p ON v.patient_id = p.person_id
        Inner Join (SELECT DISTINCT v.visit_id
          FROM encounter en
          INNER JOIN visit v ON v.visit_id = en.visit_id AND en.voided = 0 AND en.encounter_type =
            (SELECT encounter_type_id
              FROM encounter_type
            WHERE name = "ADMISSION")) v1 on v1.visit_id = v.visit_id
        INNER JOIN encounter e ON v.visit_id = e.visit_id AND e.voided = 0
        INNER JOIN obs o ON e.encounter_id = o.encounter_id
        INNER JOIN concept_name cn ON o.value_coded = cn.concept_id AND cn.concept_name_type = "FULLY_SPECIFIED" AND cn.voided is FALSE
        JOIN location l on l.uuid=${visit_location_uuid} and v.location_id = l.location_id
        left outer join visit_attribute va on va.visit_id = v.visit_id and va.attribute_type_id =
          (select visit_attribute_type_id from visit_attribute_type where name="Admission Status") and va.voided = 0
        WHERE v.date_stopped IS NULL AND v.voided = 0 AND o.voided = 0 AND cn.name = "Transfer Patient"
          AND NOT EXISTS (
            SELECT 1 FROM encounter ae
            JOIN encounter_type aet ON ae.encounter_type = aet.encounter_type_id
            WHERE ae.visit_id = v.visit_id AND ae.voided = 0
              AND aet.name IN ("TRANSFER", "DISCHARGE")
              AND ae.encounter_datetime > o.obs_datetime
          )

  UNION

  SELECT
          concat(pn2.given_name, '' '', ifnull(pn2.family_name,'''')) AS name,
          pi2.identifier AS identifier,
          concat("", p2.uuid) AS uuid,
          concat("", v2.uuid) AS activeVisitUuid,
          IF(va2.value_reference = "Admitted", "true", "false") as hasBeenAdmitted,
          ifnull(ord.date_activated, ord.date_created) as sortDate
        FROM orders ord
        JOIN order_type ot ON ord.order_type_id = ot.order_type_id
        JOIN concept c2 ON ord.concept_id = c2.concept_id
        JOIN concept_name cn2 ON c2.concept_id = cn2.concept_id AND cn2.concept_name_type = "FULLY_SPECIFIED" AND cn2.voided is FALSE
        JOIN encounter e2 ON ord.encounter_id = e2.encounter_id
        JOIN visit v2 ON e2.visit_id = v2.visit_id
        JOIN person p2 ON v2.patient_id = p2.person_id
        JOIN person_name pn2 ON p2.person_id = pn2.person_id AND pn2.voided = 0
        JOIN patient_identifier pi2 ON v2.patient_id = pi2.patient_id AND pi2.voided is FALSE
        JOIN patient_identifier_type pit2 ON pi2.identifier_type = pit2.patient_identifier_type_id
        JOIN global_property gp2 ON gp2.property="bahmni.primaryIdentifierType" and gp2.property_value=pit2.uuid
        JOIN location l2 ON l2.uuid=${visit_location_uuid} and v2.location_id = l2.location_id
        left outer join visit_attribute va2 on va2.visit_id = v2.visit_id and va2.attribute_type_id =
          (select visit_attribute_type_id from visit_attribute_type where name="Admission Status") and va2.voided = 0
        Inner Join (SELECT DISTINCT v.visit_id
          FROM encounter en
          INNER JOIN visit v ON v.visit_id = en.visit_id AND en.voided = 0 AND en.encounter_type =
            (SELECT encounter_type_id
              FROM encounter_type
            WHERE name = "ADMISSION")) v3 on v3.visit_id = v2.visit_id
        WHERE ot.name = ''ADT Order'' AND cn2.name = ''Transfer Patient'' AND ord.voided = 0
          AND ord.order_action <> ''DISCONTINUE'' AND ord.date_stopped IS NULL
          AND ifnull(ord.fulfiller_status, '''') <> ''COMPLETED''
          AND (ord.auto_expire_date IS NULL OR ord.auto_expire_date > now())
          AND v2.date_stopped IS NULL AND v2.voided = 0
          AND NOT EXISTS (
            SELECT 1 FROM encounter ae2
            JOIN encounter_type aet2 ON ae2.encounter_type = aet2.encounter_type_id
            WHERE ae2.visit_id = v2.visit_id AND ae2.voided = 0
              AND aet2.name IN (''TRANSFER'', ''DISCHARGE'')
              AND ae2.encounter_datetime > ifnull(ord.date_activated, ord.date_created)
          )
          AND NOT EXISTS (
            SELECT 1 FROM orders ord_later2
            JOIN order_type ot_later2 ON ord_later2.order_type_id = ot_later2.order_type_id
            JOIN concept_name cn_later2 ON ord_later2.concept_id = cn_later2.concept_id AND cn_later2.concept_name_type = "FULLY_SPECIFIED" AND cn_later2.voided is FALSE
            JOIN encounter e_later2 ON ord_later2.encounter_id = e_later2.encounter_id
            WHERE e_later2.visit_id = v2.visit_id AND ord_later2.voided = 0
              AND ord_later2.order_action <> ''DISCONTINUE'' AND ord_later2.date_stopped IS NULL
              AND ot_later2.name = ''ADT Order''
              AND cn_later2.name = ''Transfer Patient''
              AND (ifnull(ord_later2.fulfiller_status, '''') = ''COMPLETED'' or ord_later2.auto_expire_date is null or ord_later2.auto_expire_date > now())
              AND ifnull(ord_later2.date_activated, ord_later2.date_created) > ifnull(ord.date_activated, ord.date_created)
          )
) combined
) deduped WHERE rn = 1',
  'Lists patients with a pending Transfer order (observation-based legacy or ADT order-based) in an open, admitted visit that has not yet been fulfilled by a TRANSFER/DISCHARGE encounter; keeps only the most recent qualifying row per patient identifier',
  uuid()
);
