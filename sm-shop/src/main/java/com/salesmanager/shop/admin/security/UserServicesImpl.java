package com.salesmanager.shop.admin.security;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.user.GroupService;
import com.salesmanager.core.business.services.user.PermissionService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.GroupType;
import com.salesmanager.core.model.user.Permission;
import com.salesmanager.shop.constants.Constants;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * 
 * @author casams1
 *         http://stackoverflow.com/questions/5105776/spring-security-with
 *         -custom-user-details
 */
@Service("userDetailsService")
public class UserServicesImpl implements WebUserServices{
	
	private static final Logger LOGGER = LoggerFactory.getLogger(UserServicesImpl.class);
	
	private static final String DEFAULT_ADMIN = "admin@shopizer.com";
	
	/** Password of the default administrator in older versions, only used to detect and replace it */
	private static final String KNOWN_PASSWORD = "password";
	
	private static final int MIN_PASSWORD_LENGTH = 12;
	
	@Value("${SHOPIZER_ADMIN_PASSWORD:}")
	private String initialAdminPassword;

	@Inject
	private UserService userService;
	

	@Inject
	private MerchantStoreService merchantStoreService;
	
	@Inject
	@Named("passwordEncoder")
	private PasswordEncoder passwordEncoder;
	

	
	@Inject
	protected PermissionService  permissionService;
	
	@Inject
	protected GroupService   groupService;
	
	public final static String ROLE_PREFIX = "ROLE_";
	
	
	
	public UserDetails loadUserByUsername(String userName)
			throws UsernameNotFoundException, DataAccessException {

		com.salesmanager.core.model.user.User user = null;
		Collection<GrantedAuthority> authorities = new ArrayList<GrantedAuthority>();
		
		try {

			user = userService.getByUserName(userName);

			if(user==null) {
				return null;
			}

			GrantedAuthority role = new SimpleGrantedAuthority(ROLE_PREFIX + Constants.PERMISSION_AUTHENTICATED);//required to login
			authorities.add(role);
	
			List<Integer> groupsId = new ArrayList<Integer>();
			List<Group> groups = user.getGroups();
			for(Group group : groups) {
				
				
				groupsId.add(group.getId());
				
			}
			
	
	    	
	    	List<Permission> permissions = permissionService.getPermissions(groupsId);
	    	for(Permission permission : permissions) {
	    		GrantedAuthority auth = new SimpleGrantedAuthority(ROLE_PREFIX + permission.getPermissionName());
	    		authorities.add(auth);
	    	}
    	
		} catch (Exception e) {
			LOGGER.error("Exception while querrying user",e);
			throw new SecurityDataAccessException("Exception while querrying user",e);
		}
		
		
		
	
		
		User secUser = new User(userName, user.getAdminPassword(), user.isActive(), true,
				true, true, authorities);
		return secUser;
	}
	
	
	@Override
	public void checkInitialAdminPassword() {
		if(StringUtils.isBlank(initialAdminPassword) || initialAdminPassword.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException("Set the environment variable SHOPIZER_ADMIN_PASSWORD to the password for "
					+ DEFAULT_ADMIN + ", with at least " + MIN_PASSWORD_LENGTH + " characters");
		}
	}
	
	@Override
	public void replaceKnownAdminPassword() throws Exception {
		com.salesmanager.core.model.user.User admin = userService.getByUserName(DEFAULT_ADMIN);
		if(admin == null || !passwordEncoder.matches(KNOWN_PASSWORD, admin.getAdminPassword())) {
			return;
		}
		if(StringUtils.isBlank(initialAdminPassword)) {
			LOGGER.warn("{} still has the publicly known default password. Change it, or restart with the environment "
					+ "variable SHOPIZER_ADMIN_PASSWORD to replace it", DEFAULT_ADMIN);
			return;
		}
		checkInitialAdminPassword();
		admin.setAdminPassword(passwordEncoder.encode(initialAdminPassword));
		userService.saveOrUpdate(admin);
		LOGGER.warn("Replaced the publicly known default password of {} with SHOPIZER_ADMIN_PASSWORD", DEFAULT_ADMIN);
	}
	
	
	@Override
	public void createDefaultAdmin() throws Exception {

		  checkInitialAdminPassword();

		  MerchantStore store = merchantStoreService.getByCode(MerchantStore.DEFAULT_STORE);

		  String password = passwordEncoder.encode(initialAdminPassword);
		  
		  List<Group> groups = groupService.listGroup(GroupType.ADMIN);
		  
		  //creation of the super admin
		  com.salesmanager.core.model.user.User user = new com.salesmanager.core.model.user.User(DEFAULT_ADMIN,password,DEFAULT_ADMIN);
		  user.setFirstName("Administrator");
		  user.setLastName("User");
		  
		  for(Group group : groups) {
			  if(group.getGroupName().equals(Constants.GROUP_SUPERADMIN) || group.getGroupName().equals(Constants.GROUP_ADMIN)) {
				  user.getGroups().add(group);
			  }
		  }

		  user.setMerchantStore(store);		  
		  userService.create(user);
		
		
	}



}
