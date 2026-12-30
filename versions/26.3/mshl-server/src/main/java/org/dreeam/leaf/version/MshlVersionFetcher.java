package org.dreeam.leaf.version;

import org.galemc.gale.version.AbstractPaperVersionFetcher;

/** MSHL 새 빌드가 있는지 GitHub 저장소의 커밋을 기준으로 확인합니다. */
public class MshlVersionFetcher extends AbstractPaperVersionFetcher {

    public static final String DOWNLOAD_PAGE = "https://github.com/MSHL-Program/MSHLmc/releases";

    public MshlVersionFetcher() {
        super(DOWNLOAD_PAGE, "MSHL", "MSHL", "MSHL-Program", "MSHLmc", ApiType.GITHUB);
    }
}
