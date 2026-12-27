package com.moneycomics.mail;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;

import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.InitialDirContext;

import org.springframework.stereotype.Component;

/** JDK에 들어 있는 DNS 조회 기능. 레코드가 없으면 빈 목록을 돌려준다. */
@Component
class DnsLookup {

	List<String> find(String name, String type) throws NamingException {
		Hashtable<String, String> env = new Hashtable<>();
		env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
		env.put(Context.PROVIDER_URL, "dns:");
		env.put("com.sun.jndi.dns.timeout.initial", "2000");
		env.put("com.sun.jndi.dns.timeout.retries", "2");
		InitialDirContext context = new InitialDirContext(env);
		try {
			Attribute attribute = context.getAttributes(name, new String[] { type }).get(type);
			List<String> values = new ArrayList<>();
			for (int i = 0; attribute != null && i < attribute.size(); i++) {
				// 긴 TXT 값은 "앞부분" "뒷부분"처럼 나뉘어 온다.
				values.add(attribute.get(i).toString().replace("\" \"", "").replace("\"", ""));
			}
			return values;
		}
		catch (NameNotFoundException e) {
			return List.of();
		}
		finally {
			context.close();
		}
	}
}
