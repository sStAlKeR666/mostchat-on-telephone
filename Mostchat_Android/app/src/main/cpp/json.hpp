#pragma once
#include <cctype>
#include <cstdint>
#include <cstdio>
#include <map>
#include <stdexcept>
#include <string>
#include <vector>

namespace mc {

class Json {
public:
    enum class Type { Null, Bool, Int, Double, String, Array, Object };

    using Array = std::vector<Json>;
    using Object = std::map<std::string, Json>;

private:
    Type type_ = Type::Null;
    bool bval_ = false;
    int64_t ival_ = 0;
    double dval_ = 0.0;
    std::string sval_;
    Array aval_;
    Object oval_;

public:
    Json() : type_(Type::Null) {}
    Json(std::nullptr_t) : type_(Type::Null) {}
    Json(bool b) : type_(Type::Bool), bval_(b) {}
    Json(int i) : type_(Type::Int), ival_(i) {}
    Json(int64_t i) : type_(Type::Int), ival_(i) {}
    Json(double d) : type_(Type::Double), dval_(d) {}
    Json(const char* s) : type_(Type::String), sval_(s ? s : "") {}
    Json(std::string s) : type_(Type::String), sval_(std::move(s)) {}
    Json(Array a) : type_(Type::Array), aval_(std::move(a)) {}
    Json(Object o) : type_(Type::Object), oval_(std::move(o)) {}

    static Json array() { return Json(Array{}); }
    static Json object() { return Json(Object{}); }

    Type type() const { return type_; }
    bool is_null() const { return type_ == Type::Null; }
    bool is_bool() const { return type_ == Type::Bool; }
    bool is_number() const { return type_ == Type::Int || type_ == Type::Double; }
    bool is_string() const { return type_ == Type::String; }
    bool is_array() const { return type_ == Type::Array; }
    bool is_object() const { return type_ == Type::Object; }

    bool as_bool(bool def = false) const {
        if (type_ == Type::Bool) return bval_;
        if (type_ == Type::Int) return ival_ != 0;
        return def;
    }

    int64_t as_int(int64_t def = 0) const {
        if (type_ == Type::Int) return ival_;
        if (type_ == Type::Double) return static_cast<int64_t>(dval_);
        if (type_ == Type::Bool) return bval_ ? 1 : 0;
        return def;
    }

    double as_double(double def = 0.0) const {
        if (type_ == Type::Double) return dval_;
        if (type_ == Type::Int) return static_cast<double>(ival_);
        return def;
    }

    std::string as_string(const std::string& def = "") const {
        if (type_ == Type::String) return sval_;
        if (type_ == Type::Int) return std::to_string(ival_);
        if (type_ == Type::Bool) return bval_ ? "true" : "false";
        return def;
    }

    const Array& as_array() const {
        static const Array empty;
        return type_ == Type::Array ? aval_ : empty;
    }
    Array& as_array_mut() {
        if (type_ != Type::Array) { type_ = Type::Array; aval_.clear(); }
        return aval_;
    }

    const Object& as_object() const {
        static const Object empty;
        return type_ == Type::Object ? oval_ : empty;
    }
    Object& as_object_mut() {
        if (type_ != Type::Object) { type_ = Type::Object; oval_.clear(); }
        return oval_;
    }

    bool contains(const std::string& key) const {
        return type_ == Type::Object && oval_.find(key) != oval_.end();
    }

    const Json& get(const std::string& key) const {
        static const Json null_json;
        if (type_ != Type::Object) return null_json;
        auto it = oval_.find(key);
        return it != oval_.end() ? it->second : null_json;
    }

    std::string get_str(const std::string& key, const std::string& def = "") const {
        const auto& v = get(key);
        return v.is_null() ? def : v.as_string(def);
    }

    int64_t get_int(const std::string& key, int64_t def = 0) const {
        const auto& v = get(key);
        return v.is_null() ? def : v.as_int(def);
    }

    bool get_bool(const std::string& key, bool def = false) const {
        const auto& v = get(key);
        return v.is_null() ? def : v.as_bool(def);
    }

    Json& operator[](const std::string& key) {
        if (type_ != Type::Object) { type_ = Type::Object; oval_.clear(); }
        return oval_[key];
    }

    const Json& operator[](size_t idx) const {
        static const Json null_json;
        if (type_ != Type::Array || idx >= aval_.size()) return null_json;
        return aval_[idx];
    }

    void push_back(Json v) {
        as_array_mut().push_back(std::move(v));
    }

    size_t size() const {
        if (type_ == Type::Array) return aval_.size();
        if (type_ == Type::Object) return oval_.size();
        return 0;
    }

    static std::string escape_string(const std::string& s) {
        std::string out;
        out.reserve(s.size() + 8);
        out.push_back('"');
        for (unsigned char c : s) {
            switch (c) {
                case '"': out += "\\\""; break;
                case '\\': out += "\\\\"; break;
                case '\b': out += "\\b"; break;
                case '\f': out += "\\f"; break;
                case '\n': out += "\\n"; break;
                case '\r': out += "\\r"; break;
                case '\t': out += "\\t"; break;
                default:
                    if (c < 0x20) {
                        char buf[8];
                        std::snprintf(buf, sizeof(buf), "\\u%04x", c);
                        out += buf;
                    } else {
                        out.push_back(static_cast<char>(c));
                    }
            }
        }
        out.push_back('"');
        return out;
    }

    std::string dump() const {
        switch (type_) {
            case Type::Null: return "null";
            case Type::Bool: return bval_ ? "true" : "false";
            case Type::Int: return std::to_string(ival_);
            case Type::Double: {
                char buf[64];
                std::snprintf(buf, sizeof(buf), "%.15g", dval_);
                return buf;
            }
            case Type::String: return escape_string(sval_);
            case Type::Array: {
                std::string out = "[";
                for (size_t i = 0; i < aval_.size(); ++i) {
                    if (i > 0) out += ",";
                    out += aval_[i].dump();
                }
                out += "]";
                return out;
            }
            case Type::Object: {
                std::string out = "{";
                bool first = true;
                for (const auto& kv : oval_) {
                    if (!first) out += ",";
                    first = false;
                    out += escape_string(kv.first) + ":" + kv.second.dump();
                }
                out += "}";
                return out;
            }
        }
        return "null";
    }

    static Json parse(const std::string& text) {
        size_t pos = 0;
        return parse_value(text, pos);
    }

private:
    static void skip_ws(const std::string& s, size_t& pos) {
        while (pos < s.size() && std::isspace(static_cast<unsigned char>(s[pos]))) ++pos;
    }

    static void append_utf8(std::string& out, uint32_t cp) {
        if (cp <= 0x7F) {
            out.push_back(static_cast<char>(cp));
        } else if (cp <= 0x7FF) {
            out.push_back(static_cast<char>(0xC0 | ((cp >> 6) & 0x1F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else if (cp <= 0xFFFF) {
            out.push_back(static_cast<char>(0xE0 | ((cp >> 12) & 0x0F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else {
            out.push_back(static_cast<char>(0xF0 | ((cp >> 18) & 0x07)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }

    static uint32_t parse_hex4(const std::string& s, size_t& pos) {
        if (pos + 4 > s.size()) throw std::runtime_error("Invalid unicode escape");
        uint32_t val = 0;
        for (int i = 0; i < 4; ++i) {
            char c = s[pos++];
            val <<= 4;
            if (c >= '0' && c <= '9') val |= (c - '0');
            else if (c >= 'a' && c <= 'f') val |= (c - 'a' + 10);
            else if (c >= 'A' && c <= 'F') val |= (c - 'A' + 10);
            else throw std::runtime_error("Invalid hex digit");
        }
        return val;
    }

    static std::string parse_string(const std::string& s, size_t& pos) {
        if (pos >= s.size() || s[pos] != '"') throw std::runtime_error("Expected '\"'");
        ++pos;
        std::string out;
        while (pos < s.size()) {
            char c = s[pos++];
            if (c == '"') return out;
            if (c == '\\') {
                if (pos >= s.size()) throw std::runtime_error("Unterminated escape");
                char e = s[pos++];
                switch (e) {
                    case '"': out.push_back('"'); break;
                    case '\\': out.push_back('\\'); break;
                    case '/': out.push_back('/'); break;
                    case 'b': out.push_back('\b'); break;
                    case 'f': out.push_back('\f'); break;
                    case 'n': out.push_back('\n'); break;
                    case 'r': out.push_back('\r'); break;
                    case 't': out.push_back('\t'); break;
                    case 'u': {
                        uint32_t cp = parse_hex4(s, pos);
                        if (cp >= 0xD800 && cp <= 0xDBFF && pos + 2 <= s.size() && s[pos] == '\\' && s[pos + 1] == 'u') {
                            pos += 2;
                            uint32_t low = parse_hex4(s, pos);
                            cp = 0x10000 + (((cp - 0xD800) << 10) | (low - 0xDC00));
                        }
                        append_utf8(out, cp);
                        break;
                    }
                    default: out.push_back(e); break;
                }
            } else {
                out.push_back(c);
            }
        }
        throw std::runtime_error("Unterminated string");
    }

    static Json parse_value(const std::string& s, size_t& pos) {
        skip_ws(s, pos);
        if (pos >= s.size()) return Json(nullptr);
        char c = s[pos];
        if (c == 'n') {
            if (s.compare(pos, 4, "null") == 0) { pos += 4; return Json(nullptr); }
            throw std::runtime_error("Invalid literal");
        }
        if (c == 't') {
            if (s.compare(pos, 4, "true") == 0) { pos += 4; return Json(true); }
            throw std::runtime_error("Invalid literal");
        }
        if (c == 'f') {
            if (s.compare(pos, 5, "false") == 0) { pos += 5; return Json(false); }
            throw std::runtime_error("Invalid literal");
        }
        if (c == '"') return Json(parse_string(s, pos));
        if (c == '[') {
            ++pos;
            Json arr = Json::array();
            skip_ws(s, pos);
            if (pos < s.size() && s[pos] == ']') { ++pos; return arr; }
            while (pos < s.size()) {
                arr.push_back(parse_value(s, pos));
                skip_ws(s, pos);
                if (pos < s.size() && s[pos] == ',') { ++pos; continue; }
                if (pos < s.size() && s[pos] == ']') { ++pos; return arr; }
                throw std::runtime_error("Expected ',' or ']'");
            }
            throw std::runtime_error("Unterminated array");
        }
        if (c == '{') {
            ++pos;
            Json obj = Json::object();
            skip_ws(s, pos);
            if (pos < s.size() && s[pos] == '}') { ++pos; return obj; }
            while (pos < s.size()) {
                skip_ws(s, pos);
                std::string k = parse_string(s, pos);
                skip_ws(s, pos);
                if (pos >= s.size() || s[pos] != ':') throw std::runtime_error("Expected ':'");
                ++pos;
                obj[k] = parse_value(s, pos);
                skip_ws(s, pos);
                if (pos < s.size() && s[pos] == ',') { ++pos; continue; }
                if (pos < s.size() && s[pos] == '}') { ++pos; return obj; }
                throw std::runtime_error("Expected ',' or '}'");
            }
            throw std::runtime_error("Unterminated object");
        }
        if (c == '-' || std::isdigit(static_cast<unsigned char>(c))) {
            size_t start = pos;
            bool is_float = false;
            if (s[pos] == '-') ++pos;
            while (pos < s.size() && std::isdigit(static_cast<unsigned char>(s[pos]))) ++pos;
            if (pos < s.size() && s[pos] == '.') {
                is_float = true;
                ++pos;
                while (pos < s.size() && std::isdigit(static_cast<unsigned char>(s[pos]))) ++pos;
            }
            if (pos < s.size() && (s[pos] == 'e' || s[pos] == 'E')) {
                is_float = true;
                ++pos;
                if (pos < s.size() && (s[pos] == '+' || s[pos] == '-')) ++pos;
                while (pos < s.size() && std::isdigit(static_cast<unsigned char>(s[pos]))) ++pos;
            }
            std::string num_str = s.substr(start, pos - start);
            if (is_float) return Json(std::stod(num_str));
            return Json(static_cast<int64_t>(std::stoll(num_str)));
        }
        throw std::runtime_error("Unexpected character in JSON");
    }
};

} // namespace mc
