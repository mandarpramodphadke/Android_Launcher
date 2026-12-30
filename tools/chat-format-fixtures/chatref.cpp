// Renders turns with llama.cpp's own chat template code (src/llama-chat.cpp), for the
// ChatPrompts golden tests (see make_fixtures.py). Usage: chatref <template-file> <turns-file> <0|1>
// Turns file: role \x1f content \x1e, repeated. Prints the prompt; the template id and result go to stderr.
#include "llama-chat.h"
#include "llama.h"
#include <fstream>
#include <iostream>
#include <iterator>
#include <string>
#include <vector>

static std::string slurp(const char* path) {
    std::ifstream f(path, std::ios::binary);
    return std::string((std::istreambuf_iterator<char>(f)), std::istreambuf_iterator<char>());
}

int main(int argc, char** argv) {
    if (argc != 4) return 2;
    const std::string tmpl = slurp(argv[1]);
    const std::string data = slurp(argv[2]);
    std::vector<std::string> roles, contents;
    size_t pos = 0;
    while (pos < data.size()) {
        size_t sep = data.find('\x1f', pos);
        size_t end = data.find('\x1e', sep);
        roles.push_back(data.substr(pos, sep - pos));
        contents.push_back(data.substr(sep + 1, end - sep - 1));
        pos = end + 1;
    }
    std::vector<llama_chat_message> messages(roles.size());
    std::vector<const llama_chat_message*> chat;
    for (size_t i = 0; i < roles.size(); i++) {
        messages[i] = {roles[i].c_str(), contents[i].c_str()};
        chat.push_back(&messages[i]);
    }
    const llm_chat_template t = llm_chat_detect_template(tmpl);
    std::string out;
    const int32_t rc = llm_chat_apply_template(t, chat, out, argv[3][0] == '1');
    std::cerr << static_cast<int>(t) << " " << rc << "\n";
    std::cout << out;
    return rc < 0 ? 1 : 0;
}
