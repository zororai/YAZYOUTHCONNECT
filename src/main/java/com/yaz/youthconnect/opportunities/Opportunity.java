package com.yaz.youthconnect.opportunities;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.yaz.youthconnect.common.Activatable;

/** Fields shared by Job, Scholarship and NgoGrant. */
public interface Opportunity extends Activatable {

    String getTitle();

    void setTitle(String title);

    String getDescription();

    void setDescription(String description);

    String getApplyLink();

    void setApplyLink(String link);

    String getLearnMoreLink();

    void setLearnMoreLink(String link);

    String getLogo();

    void setLogo(String logo);

    Instant getCreatedAt();

    /** Scholarship and NGO grant only. */
    interface Funded extends Opportunity {

        BigDecimal getAmount();

        void setAmount(BigDecimal amount);

        LocalDate getDeadline();

        void setDeadline(LocalDate deadline);
    }
}
