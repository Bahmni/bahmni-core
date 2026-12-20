package org.bahmni.module.bahmnicore.service.impl;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.bahmni.module.bahmnicommons.api.visitlocation.BahmniVisitLocationServiceImpl;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.bahmni.module.bahmnicore.service.RowMapper;
import org.bahmni.module.bahmnicore.service.SqlSearchService;
import org.bahmni.module.bahmnicore.util.SqlQueryHelper;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.util.DatabaseUpdater;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class SqlSearchServiceImpl implements SqlSearchService {
    private AdministrationService administrationService;
    private SqlSearchParamStoreImpl searchParamStore;

    private static Logger logger = LogManager.getLogger(SqlSearchServiceImpl.class);

    // Every query id resolves to a different saved query, so each id carries its own required
    // privileges. The map is a global property with entries "queryId=Privilege,Privilege"
    // separated by ';' or new lines; ALL listed privileges are required. Query ids without an
    // entry fall back to Get Patients, which every query this module ships needs anyway.
    static final String PRIVILEGE_MAP_PROPERTY = "bahmni.sqlSearch.privilegeMap";
    static final List<String> DEFAULT_REQUIRED_PRIVILEGES =
            Collections.singletonList(PrivilegeConstants.GET_PATIENTS);

    public void setAdministrationService(AdministrationService administrationService) {
        this.administrationService = administrationService;
    }

    public void setSearchParamStore(SqlSearchParamStoreImpl searchParamStore) {
        this.searchParamStore = searchParamStore;
    }

    @Override
    public List<SimpleObject>  search(String queryId, Map<String, String[]> params) {
        assertCallerMayRun(queryId);
        Map<String, String[]> updatedParams = conditionallyAddVisitLocation(params);
        updatedParams.put("user_locale", new String[] { Context.getUserContext().getLocale().getLanguage() } );
        Map<String, String[]> mergedParams = addQueryParamsFromStore(updatedParams);
        List<SimpleObject> results = new ArrayList<>();
        SqlQueryHelper sqlQueryHelper = new SqlQueryHelper();
        String query = getSql(queryId);
        debugPrintQueryParams(queryId, mergedParams);
        try( Connection conn = DatabaseUpdater.getConnection();
            PreparedStatement statement = sqlQueryHelper.constructPreparedStatement(query,mergedParams,conn);
            ResultSet resultSet = statement.executeQuery()) {
            RowMapper rowMapper = new RowMapper();
            while (resultSet.next()) {
                results.add(rowMapper.mapRow(resultSet));
            }
            return results;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void debugPrintQueryParams(String queryId, Map<String, String[]> mergedParams) {
        logger.debug(String.format("Query Params for %s : %s", queryId,
            mergedParams.entrySet().stream()
                .map(entry -> entry.getKey())
                .reduce((s, e) -> s.concat(",").concat(e))
                .orElse("")));
    }

    private String getSql(String queryId) {
        String query = administrationService.getGlobalProperty(queryId);
        if (query == null) throw new RuntimeException("No such query:" + queryId);
        return query;
    }

    void assertCallerMayRun(String queryId) {
        if (!Context.isAuthenticated()) {
            throw new APIAuthenticationException("Authentication required to run sql search queries");
        }
        List<String> requiredPrivileges = requiredPrivilegesFor(queryId);
        for (String privilege : requiredPrivileges) {
            if (!Context.hasPrivilege(privilege)) {
                throw new APIAuthenticationException("Privileges required to run query " + queryId
                        + ": " + String.join(", ", requiredPrivileges));
            }
        }
    }

    List<String> requiredPrivilegesFor(String queryId) {
        String privilegeMap = administrationService.getGlobalProperty(PRIVILEGE_MAP_PROPERTY);
        if (StringUtils.isNotBlank(privilegeMap)) {
            for (String entry : privilegeMap.split("[;\\r\\n]+")) {
                String[] parts = entry.split("=", 2);
                if (parts.length == 2 && queryId.equals(parts[0].trim())) {
                    List<String> privileges = Arrays.stream(parts[1].split(","))
                            .map(String::trim)
                            .filter(StringUtils::isNotBlank)
                            .collect(Collectors.toList());
                    // A matching entry that names no privilege falls back to the safe default
                    // rather than allowing every caller.
                    return privileges.isEmpty() ? DEFAULT_REQUIRED_PRIVILEGES : privileges;
                }
            }
        }
        return DEFAULT_REQUIRED_PRIVILEGES;
    }

    private Map<String, String[]> conditionallyAddVisitLocation(Map<String, String[]> params) {
        Map<String, String[]> updatedParams = new HashMap<>(params);
        if (params.containsKey("location_uuid")) {
            String locationUuid = params.get("location_uuid")[0];
            String visitLocation = new BahmniVisitLocationServiceImpl(Context.getLocationService()).getVisitLocationUuid(locationUuid);
            String[] visitLocationValue = {visitLocation};
            updatedParams.put("visit_location_uuid", visitLocationValue);
        }
        return updatedParams;
    }

    private Map<String, String[]> addQueryParamsFromStore(Map<String, String[]> params) {
        Map<String, String[]> updatedParams = new HashMap<>(params);
        if (!searchParamStore.isInitialized()) {
            searchParamStore.initQueryParamStore();
        }
        Map<String, Object> searchableParameters = searchParamStore.getSearchableParameters();
        searchableParameters.entrySet().forEach(entry -> {
            updatedParams.put(entry.getKey(), new String[] { entry.getValue().toString() } );
        });
        return updatedParams;
    }
}
