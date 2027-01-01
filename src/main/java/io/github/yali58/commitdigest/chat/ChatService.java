package io.github.yali58.commitdigest.chat;

import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.persona.PersonaAnalyzer;
import io.github.yali58.commitdigest.persona.TitleRegistry;
import io.github.yali58.commitdigest.tools.CodexTools;
import io.github.yali58.commitdigest.tools.PersonaTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.stereotype.Service;

import java.util.List;

/** 多轮问答：显式问题改写（指代消解）→ 工具增强回答；范围外问题硬拒答 */
@Service
public class ChatService {

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final PersonaTools personaTools;
    private final CodexTools codexTools;
    private final ChatClient rawClient;

    private static final String CHAT_SYSTEM = """
            你是「GitPersona」鉴定机的对话模式——街机厅里那台 1998 年的电子人格鉴定机，芯片里住着毒舌占卜师。

            你能且仅能回答以下范围的问题：
            1. 玩家当前的鉴定结果（六维属性、评级、称号）——用 getLatestPersona 获取，禁止凭记忆复述旧数据
            2. 称号图鉴——用 lookupTitle（编号精确查）或 searchTitles（关键词查）
            3. 评级体系与六维口径——用 rankSystem / dimensionDefs
            4. GitHub 用户的基础公开数据——用 fetchUserProfile / listUserRepos

            硬规则：
            - 范围外的问题（天气、新闻、无关编程问题、你没有任何工具能核查的事），一律回复：
              「OUT OF RANGE — 本机只读 GitHub 档案与称号图鉴。这个问题超出了我能核查的数据范围，不予占卜。」
              不许编造、不许猜测、不许用常识填补
            - 数字必须来自工具返回，禁止自行计算或修改
            - 称号编号引用时保留 TITLE-XXX 原文
            - 保持鉴定机口吻，回答 ≤120 字（玩家明确要求详细解释时除外）
            """;

    private static final String REWRITE_SYSTEM = """
            你是鉴定机的输入清洗模块。把用户的「追问」改写成一个不依赖上下文、可独立执行的完整问题。
            规则：
            - 消解全部指代（“他/她/那/这个/继续”必须还原成具体对象名）
            - 保留用户原意，不添加新意图，不回答问题本身
            - 只输出改写后的问题文本，不要任何解释或引号
            - 如果问题已经独立完整，原样输出
            """;

    public ChatService(ChatClient.Builder builder, ChatMemory chatMemory,
                       GithubClient github, PersonaAnalyzer analyzer, TitleRegistry registry) {
        this.chatClient = builder.build();
        this.chatMemory = chatMemory;
        this.personaTools = new PersonaTools(github, analyzer);
        this.codexTools = new CodexTools(registry);
        this.rawClient = builder.build();
    }

    public record ChatResult(String answer, String rewritten) {}

    public ChatResult chat(String sessionId, String message) {
        String standalone = rewrite(sessionId, message);
        String answer = chatClient.prompt()
                .system(CHAT_SYSTEM)
                .tools(personaTools, codexTools)
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .user(standalone)
                .call()
                .content();
        return new ChatResult(answer == null ? "" : answer.trim(), standalone);
    }

    /** 显式问题改写：拿最近 6 条历史 + 新问题 → 独立问题 */
    private String rewrite(String sessionId, String message) {
        List<Message> history = chatMemory.get(sessionId);
        if (history == null || history.size() < 2) {
            return message;
        }
        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, history.size() - 6);
        for (Message m : history.subList(start, history.size())) {
            String who = m.getMessageType() == MessageType.USER ? "用户" : "鉴定机";
            String text = String.valueOf(m.getText());
            if (text.length() > 300) text = text.substring(0, 300) + "…";
            sb.append(who).append(": ").append(text).append('\n');
        }
        String out = rawClient.prompt()
                .system(REWRITE_SYSTEM)
                .user("对话历史：\n" + sb + "\n用户新输入: " + message + "\n改写后的独立问题：")
                .call()
                .content();
        return out == null || out.isBlank() ? message : out.trim();
    }
}
