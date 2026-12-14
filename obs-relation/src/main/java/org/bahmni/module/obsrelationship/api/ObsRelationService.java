package org.bahmni.module.obsrelationship.api;


import org.bahmni.module.obsrelationship.model.ObsRelationship;
import org.bahmni.module.obsrelationship.model.ObsRelationshipType;
import org.openmrs.Obs;
import org.openmrs.annotation.Authorized;
import org.openmrs.util.PrivilegeConstants;

import java.util.List;

public interface ObsRelationService {
    ObsRelationship saveOrUpdate(ObsRelationship obsRelationship);
    ObsRelationshipType saveOrUpdateRelationshipType(ObsRelationshipType obsRelationshipType);
    ObsRelationship getRelationByUuid(String uuid);
    List<ObsRelationship> getRelationsBy(Obs sourceObs, Obs targetObs);

    List<ObsRelationship> getRelationsWhereSourceObsInEncounter(String encounterUuid);

    List<ObsRelationshipType> getAllRelationshipTypes();
    ObsRelationshipType getRelationshipTypeByName(String name);

    @Authorized(PrivilegeConstants.GET_OBS)
    List<ObsRelationship> getObsRelationshipsByTargetObsUuid(String targetObsUuid);
}
