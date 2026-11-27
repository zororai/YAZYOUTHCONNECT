package com.yaz.youthconnect.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * The Django app created the single Helpline row and its four social links
 * through Django admin. On an empty database, create them so
 * /api/v1/details/ and /api/v1/admin/helplines/ work out of the box.
 * Existing data is never touched.
 */
@Component
public class HelplineSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(HelplineSeeder.class);

    private final HelplineRepository helplines;
    private final SocialLinkRepository socialLinks;

    public HelplineSeeder(HelplineRepository helplines, SocialLinkRepository socialLinks) {
        this.helplines = helplines;
        this.socialLinks = socialLinks;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (helplines.count() == 0) {
            Helpline h = new Helpline();
            h.setTitle("Helpline");
            h.setDescription("");
            helplines.save(h);
            log.info("Seeded default helpline (id={})", h.getId());
        }
        if (socialLinks.count() == 0) {
            for (String platform : SocialLink.PLATFORMS) {
                SocialLink link = new SocialLink();
                link.setPlatform(platform);
                link.setUrl("https://www." + platform + ".com/");
                link.setActive(false);
                socialLinks.save(link);
            }
            log.info("Seeded default social links");
        }
    }
}
